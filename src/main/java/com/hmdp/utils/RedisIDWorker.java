package com.hmdp.utils;


import cn.hutool.core.date.DateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Component
public class RedisIDWorker {
    //起始时间戳
    private static final long BEGIN_TIMESTAMP=1767225600;
    private static final int COUNT_BITS=32;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    //生成我们的id的方法
    public long RedisId(String keyPrefix){
        //生成相对的时间戳
        long second = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC);
        /**
         * 序列号的位数
         */
        long timeStamp=second-BEGIN_TIMESTAMP;

        //利用reids生成序列号
        //获取当前日期
        String date=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        Long increment = stringRedisTemplate.opsForValue().increment("icr" + keyPrefix + ":" + date);
        //通过位运算生成并返回Id
        return (timeStamp<<COUNT_BITS)|increment;
    }

}
