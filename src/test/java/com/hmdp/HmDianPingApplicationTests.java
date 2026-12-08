package com.hmdp;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hmdp.entity.Shop;
import com.hmdp.service.IShopService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
class HmDianPingApplicationTests {
    @Autowired
    private IShopService shopService;

    @Test
    void testGetShopByid(){
        Shop shop=shopService.getById(1L);
        System.out.println(shop);
    }

    @Test
    void testGetShopByidWithCondition(){
        QueryWrapper<Shop> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("type_id",1);
        List<Shop> shops=shopService.list(queryWrapper);
        for (Shop shop:shops){
            System.out.println(shop);
        }
    }


    @Test
    void testGetShopBynameWithCondition1(){
        LambdaQueryWrapper<Shop> lambdaQueryWrapper=new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(Shop::getTypeId,1);
        List<Shop> shops=shopService.list(lambdaQueryWrapper);
        for (Shop shop:shops){
            System.out.println(shop);
        }
    }

    @Test
    void addShop(){
        Shop shop=new Shop();
        shop.setName("test");
        shop.setTypeId(1L);
        shop.setArea("拱墅区");
        shop.setAddress(null);
        shop.setAvgPrice(100L);
        shop.setScore(5);
        shopService.save(shop);

        Long n= shop.getId();
        shop.setAvgPrice(120L);
        shopService.updateById(shop);

        shopService.lambdaUpdate().eq(Shop::getId,n).set(Shop::getScore,48).update();
    }


    @Test
    void page(){
        Page<Shop> page=new Page<>(2,5);
        QueryWrapper<Shop> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("type_id",1)
                .orderByDesc("score");
        Page<Shop> page1 = shopService.page(page, queryWrapper);
        System.out.println(page1.getPages());
        System.out.println(page1.getTotal());
        for (Shop shop:page1.getRecords()){
            System.out.println(shop);
        }
    }

}
