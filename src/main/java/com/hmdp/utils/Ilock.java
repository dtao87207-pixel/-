package com.hmdp.utils;

public interface Ilock {
    /**
     * 尝试获取锁并设定锁的时间
     */
    boolean trylock(long timeout);


    /**
     * 尝试释放锁
     */
    void unlock();
}
