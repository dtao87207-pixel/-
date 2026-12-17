package com.hmdp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.hmdp.dto.Result;
import com.hmdp.entity.Follow;
import com.hmdp.mapper.FollowMapper;
import com.hmdp.service.IFollowService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.UserHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class FollowServiceImpl extends ServiceImpl<FollowMapper, Follow> implements IFollowService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 开始关注与取消关注
     * @param id
     * @param isFollow
     * @return
     */
    public Result follow(Long id, Boolean isFollow) {
        Long userId = UserHolder.getUser().getId();
        String KEY ="follow:userId"+userId;
        //如果是关注的话：保存MYSQL，存入Redis
        if(isFollow){
            Follow follow = new Follow();
            follow.setUserId(userId);
            follow.setFollowUserId(userId);
            follow.setCreateTime(LocalDateTime.now());
            save(follow);

            //存入Redis
            stringRedisTemplate.opsForSet().add(KEY,follow.toString());
        }else {
            //移出Mysql
            QueryWrapper<Follow> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("follow_user_id", id);
            queryWrapper.eq("user_id", userId);
            remove(queryWrapper);
            //删除redis
            stringRedisTemplate.opsForSet().remove(KEY);
        }
        return Result.ok();
    }

    /**
     * 是否被关注
     */
    public Result isFollow(Long followId) {
        Long userId = UserHolder.getUser().getId();
        //在redis中获取数据
        String KEY ="follow:userId"+userId;
        Boolean success = stringRedisTemplate.opsForSet().isMember(KEY, followId);
        if (success){
            return Result.ok(true);
        }else {
            return Result.ok(false);
        }
    }
}
