package com.hmdp.service.impl;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.SystemConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.RedisCommand;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    /**
     * 查询商户缓存接口实现
     * @param id
     * @return
     */
    public Result  queryWithId(Long id) {

        //设置存入redis的key
        String key= RedisConstants.CACHE_SHOP_KEY + id;

        //在redis中查询是否有该用户信息
        String shopjson = null;//字符串类

        //循环，避免获取锁的过程使用递归造成的栈溢出
        for (int i=0;i<50;i++) {
            //从缓存中获取目标信息
            shopjson = stringRedisTemplate.opsForValue().get(key);
            //有---直接返回
            if(StrUtil.isNotBlank(shopjson)){
                Shop shop = JSONUtil.toBean(shopjson, Shop.class);
                return Result.ok(shop);
            }
            //没有，且数据不为null，也就是空,说明是空缓存进行判断
            if(shopjson!=null){
                return Result.fail("商铺信息不存在");
            }
            //没有---获取互斥锁，查数据库
            boolean b = trylock(id);
            //获取锁失败
            if(!b){
                //休眠并重试
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
                continue;
            }
        }
        
        //获取锁成功
        Shop shop=null;
        try {

            //双重检查，查缓存
             shopjson = stringRedisTemplate.opsForValue().get(key);
            //有---直接返回
            if(StrUtil.isNotBlank(shopjson)){
                shop = JSONUtil.toBean(shopjson, Shop.class);
                return Result.ok(shop);
            }
            //没有，且数据不为null，也就是空,说明是空缓存进行判断
            if(shopjson!=null){
                return Result.fail("商铺信息不存在");
            }
            //查询数据库
            shop = getById(id);

            //如果数据库查的是空的话，就缓存空对象
            if(shop==null){
                stringRedisTemplate.opsForValue().set(key, "",2,TimeUnit.MINUTES);
                return Result.fail("商户不存在");
            }
            //写入到缓存
            String jsonStr = JSONUtil.toJsonStr(shop);
            stringRedisTemplate.opsForValue().set(key ,jsonStr,30, TimeUnit.MINUTES);
            //释放锁
        }  finally {
            //释放锁
            unlock(id);
        }

        //返回
        return Result.ok(shop);
    }

    /**
     * 更新数据库和缓存
     * @param shop
     * @return
     */
    @Transactional
    public Result update(Shop shop) {
        //获取商品id
        Long id=shop.getId();
        //如果为空，报错
        if(id==null){
            return Result.fail("商品id为空");
        }
        //根据id更新数据库中的数据
        updateById(shop);
        //删除缓存
        String key= RedisConstants.CACHE_SHOP_KEY + id;
        stringRedisTemplate.delete(key);
        return Result.ok();

    }

    /**
     * 附近商户查询
     * @param typeId
     * @param current
     * @param x
     * @param y
     * @return
     */
    public Result queryShopByType(Integer typeId, Integer current, Double x, Double y) {
        //判断经纬度是否为空
        if(x==null||y==null){
            //1.1如果为空：普通分页并返回结果
            Page<Shop> page = query()
                    .eq("type_id", typeId)
                    .page(new Page<>(current, SystemConstants.DEFAULT_PAGE_SIZE));
            return Result.ok(page.getRecords());
        }

        //1.2如果不为空

        //2.1计算分页范围
        int from=(current-1)*SystemConstants.DEFAULT_PAGE_SIZE;
        int to=(current)*SystemConstants.DEFAULT_PAGE_SIZE;
        //执行GEO
        String key = "GEO:" + typeId;

        GeoResults<RedisGeoCommands.GeoLocation<String>> results =
                stringRedisTemplate.opsForGeo().search(
                        key,
                        GeoReference.fromCoordinate(x, y),
                        new Distance(5000),
                        RedisGeoCommands.GeoSearchCommandArgs
                                .newGeoSearchArgs()
                                .includeDistance()
                                .sortAscending()
                                .limit(to)
                );
        //解析查询结果
        if(results==null){
            return Result.ok(Collections.emptyList());
        }

        // 8. 创建商户ID集合和距离映射集合
        List<Long> ids = new ArrayList<>();
        Map<String, Distance> distanceMap = new HashMap<>();
        List<GeoResult<RedisGeoCommands.GeoLocation<String>>> list =
                results.getContent();

        //判断当前页是否还有数据
        if(list.size()<=from){
            return Result.ok(Collections.emptyList());
        }

        list.stream().skip(from).forEach(result -> {

            // 获取商户ID
            String shopId = result.getContent().getName();

            // 保存商户ID
            ids.add(Long.valueOf(shopId));

            // 获取距离
            Distance distance = result.getDistance();

            // 保存商户ID与距离的对应关系
            distanceMap.put(shopId, distance);
        });
        // 10. 将ID集合转换为字符串，用于MySQL排序
        String idStr = StrUtil.join(",", ids);

        // 11. 根据ID批量查询商户，并保持Redis中的排序
        List<Shop> shops = query()
                .in("id", ids)
                .last("ORDER BY FIELD(id," + idStr + ")")
                .list();

        // 12. 将距离信息填充到商户对象中
        for (Shop shop : shops) {
            Distance distance = distanceMap.get(shop.getId().toString());
            shop.setDistance(distance.getValue());
        }

        // 13. 返回查询结果
        return Result.ok(shops);


    }

    //创建锁
    private boolean trylock(Long id){
        Boolean aBoolean = stringRedisTemplate.opsForValue().setIfAbsent("lock" + id, "1", 10, TimeUnit.SECONDS);
        return BooleanUtil.isTrue(aBoolean);
    }

    //释放锁
    private void unlock(Long id ){
        stringRedisTemplate.delete("lock" + id);
    }
}
