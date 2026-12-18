package com.hmdp;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hmdp.entity.Shop;
import com.hmdp.service.IShopService;
import com.hmdp.utils.RedisIDWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootTest
class HmDianPingApplicationTests {
    @Autowired
    private IShopService shopService;

    @Autowired
    private RedisIDWorker redisIDWorker;

    private ExecutorService es= Executors.newFixedThreadPool(500);
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Test
    void testIdWorker() throws InterruptedException {
        CountDownLatch countDownLatch = new CountDownLatch(300);
        Runnable task=()->{
            for (int i = 0; i < 100; i++) {
                long orderid = redisIDWorker.RedisId("order");
                System.out.println("id："+orderid);
            }
            countDownLatch.countDown();
        };
        long begin = System.currentTimeMillis();
        for (int i = 0; i <300 ; i++) {
            es.submit(task);
        }
        countDownLatch.await();
       long end= System.currentTimeMillis();
       System.out.println("time:"+(end-begin));
    }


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

    /**
     * 导入商户地理位置数据
     */
    @Test
    void loadShopDate(){
        //获取所用商户数据
        List<Shop> shopList = shopService.list();
        //遍历，获取商户ID，拼接Redis KEY
        String GEO_KEY="GEO:";
        //获取商户ID，经纬度，写入GEO
        for(Shop shop:shopList){
            stringRedisTemplate.opsForGeo()
                    .add(GEO_KEY+shop.getTypeId(),
                            new Point(shop.getX(),shop.getY()),
                            shop.getId().toString());
        }
    }


}
