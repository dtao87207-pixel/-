package com.hmdp.utils;

import cn.hutool.core.lang.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

public class SimpleRedisLock implements Ilock{

    private final StringRedisTemplate stringRedisTemplate;

    private final String name;

    private final String  KEY_NAME="lock";
    private final String  ID_NAME= UUID.randomUUID().toString()+"-";

    private static final DefaultRedisScript<Long> UNLOCKSCRIPT;
    static {
        UNLOCKSCRIPT=new DefaultRedisScript<>();
        UNLOCKSCRIPT.setLocation(new ClassPathResource("unlockscript.lua"));//明确脚本的位置
        UNLOCKSCRIPT.setResultType(Long.class);//返回结果
    }

    public SimpleRedisLock(String name,StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.name = name;
    };

    @Override
    public boolean trylock(long timeout) {
        String id =ID_NAME + Thread.currentThread().getId();
        Boolean success = stringRedisTemplate.opsForValue().setIfAbsent(KEY_NAME + name, id , timeout, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success);
    }

    @Override
    public void unlock() {
       stringRedisTemplate.execute(
               UNLOCKSCRIPT,
               Collections.singletonList(KEY_NAME+name),
               ID_NAME + Thread.currentThread().getId());
    }

//    @Override
//    public void unlock() {
//        //获取线程标识
//        String id =ID_NAME + Thread.currentThread().getId();
//        //获取锁中的线程标识
//        String redis_id=stringRedisTemplate.opsForValue().get(KEY_NAME + name);
//        if(id.equals(redis_id)) {
//            stringRedisTemplate.delete(KEY_NAME + name);
//        }
//    }
}
