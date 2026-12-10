package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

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
     * 商户缓存接口实现
     * @param id
     * @return
     */
    public Result  queryWithId(Long id) {
        String key= RedisConstants.CACHE_SHOP_KEY + id;
        //在redis中查询是否有该用户信息
        String shopjson = stringRedisTemplate.opsForValue().get(key);
        //有---直接返回
        if(StrUtil.isNotBlank(shopjson)){
            Shop shop = JSONUtil.toBean(shopjson, Shop.class);
            return Result.ok(shop);
        }

        //没有---查数据库
        Shop shop = getById(id);
        //写入到缓存
        String jsonStr = JSONUtil.toJsonStr(shop);
        stringRedisTemplate.opsForValue().set(key ,jsonStr);
        //返回
        return Result.ok(shop);
    }
}
