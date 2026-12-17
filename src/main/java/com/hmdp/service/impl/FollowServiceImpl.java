package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Follow;
import com.hmdp.entity.User;
import com.hmdp.mapper.FollowMapper;
import com.hmdp.service.IFollowService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.UserHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
    @Resource
    private UserServiceImpl userServiceImpl;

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
            follow.setFollowUserId(id);
            follow.setCreateTime(LocalDateTime.now());
            boolean save = save(follow);
            if(save){
                //存入Redis,存入的是被关注者
                stringRedisTemplate.opsForSet().add(KEY,id.toString());
            }
        }else {
            //移出Mysql
            QueryWrapper<Follow> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("follow_user_id", id);
            queryWrapper.eq("user_id", userId);
            boolean remove = remove(queryWrapper);
            if (remove) {
                //删除redis
                stringRedisTemplate.opsForSet().remove(KEY,id.toString());
            }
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
        Boolean success = stringRedisTemplate.opsForSet().isMember(KEY, followId.toString());
        if (success){
            return Result.ok(true);
        }else {
            return Result.ok(false);
        }
    }

    /**
     * 展示共同关注
     *
     */
    @Override
    public Result followCommon(Long id) {
        //获取用户ID
        Long userId = UserHolder.getUser().getId();
        //设置Set Key
        String KEY1 ="follow:userId"+userId;//我方的账号
        String KEY2 ="follow:userId"+id;//对方的账号
        Set<String> intersect = stringRedisTemplate.opsForSet().intersect(KEY1, KEY2);
        //判断不为空
        if (intersect==null||intersect.isEmpty()){
            return Result.ok(Collections.emptyList());
        }
        //将类型转换为Long
        List<Long> list = intersect.stream().map(Long::valueOf).collect(Collectors.toList());

        //利用得到的id，组成List，并建立DTO返回
        List<User> userList = userServiceImpl.listByIds(list);
        List<UserDTO> userDTOS = BeanUtil.copyToList(userList, UserDTO.class);
        return  Result.ok(userDTOS);
    }
}
