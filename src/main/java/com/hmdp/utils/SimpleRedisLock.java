package com.hmdp.utils;

import cn.hutool.core.lang.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.concurrent.TimeUnit;

public class SimpleRedisLock implements Ilock{

    private final StringRedisTemplate stringRedisTemplate;

    private final String name;

    private final String  KEY_NAME="lock";
    private final String  ID_NAME= UUID.randomUUID().toString()+"-";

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
        //获取线程标识
        String id =ID_NAME + Thread.currentThread().getId();
        //获取锁中的线程标识
        String redis_id=stringRedisTemplate.opsForValue().get(KEY_NAME + name);
        if(id.equals(redis_id)) {
            stringRedisTemplate.delete(KEY_NAME + name);
        }
    }
}
