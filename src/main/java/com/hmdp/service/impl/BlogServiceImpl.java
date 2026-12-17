package com.hmdp.service.impl;

import com.hmdp.entity.Blog;
import com.hmdp.mapper.BlogMapper;
import com.hmdp.service.IBlogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.UserHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class BlogServiceImpl extends ServiceImpl<BlogMapper, Blog> implements IBlogService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    //构建redis Key
    String Key = "blog:liked:";

    /**
     * 查询是否点赞
     */
    @Override
    public Boolean isLike(Long id) {
        //获取用户ID
        Long userID = UserHolder.getUser().getId();
        //判断是否在Redis中存在
        Boolean b = stringRedisTemplate.opsForSet().isMember(Key+id, userID.toString());
        return b;
    }

    /**
     * 点赞+或不点赞的功能
     * @param id
     */
    @Override
    public void updateWithId(Long id) {
        //获取用户Id
        Long userId = UserHolder.getUser().getId();


        //判断是否点赞----在redis中是否存在
        Boolean b = stringRedisTemplate.opsForSet().isMember(Key+id, userId.toString());
        //是：-1
        if (b) {
            //删除点赞
            stringRedisTemplate.opsForSet().remove(Key, userId.toString());
            //将Mysql中的数据进行更新
            update()
                    .setSql("liked=liked-1")
                    .eq("id", id)
                    .update();
        }
        //不是：+1
        else {
            stringRedisTemplate.opsForSet().add(Key, userId.toString());
            //将Mysql中的数据进行更新
            update()
                    .setSql("liked=liked+1")
                    .eq("id", id)
                    .update();
        }
    }
}
