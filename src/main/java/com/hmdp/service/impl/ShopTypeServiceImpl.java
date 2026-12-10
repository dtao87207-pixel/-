package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;//注入缓存
    /**
     * 查询商户类型
     * @return
     */
    public List<ShopType> queryTypeList() {
        //先设置key
        String key = RedisConstants.CACHE_SHOP_TYPE;

        //判断缓存中是否存在：
        String JsonShop = stringRedisTemplate.opsForValue().get(key);
        if (StrUtil.isNotBlank(JsonShop)) {
            List<ShopType> shopTypes = JSONUtil.toList(JsonShop, ShopType.class);
            return shopTypes;
        }
        //不存在就查表
        List<ShopType> list = query().orderByAsc("sort").list();
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(list));
        return list;
    }
}
