package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Blog;
import com.hmdp.entity.User;
import com.hmdp.mapper.BlogMapper;
import com.hmdp.service.IBlogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.UserHolder;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Comparator;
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
public class BlogServiceImpl extends ServiceImpl<BlogMapper, Blog> implements IBlogService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private  UserServiceImpl userServiceImpl;
    //构建redis Key
    String Key = "blog:liked:";

    /**
     * 查询是否点赞
     */
    @Override
    public Boolean isLike(Long id) {
        //获取用户ID,但如果是未登录用户需要浏览的时候，则无法获取得到的是NULL，我们的浏览笔记功能就失败了
        UserDTO user = UserHolder.getUser();
        if(user==null){
            return false;//代表未登录用户，默认未点赞；
        }
        //判断是否在Redis中存在
        Long userId = user.getId();
        Double score = stringRedisTemplate.opsForZSet().score(Key + id, userId.toString());
        if(score==null){
            return false;
        }
        return true;
    }

    /**
     * 点赞+或不点赞的功能
     * @param id
     */
    @Override
    public void updateWithId(Long id) {
        //获取用户Id
        Long userId = UserHolder.getUser().getId();
        String key=Key+id;

        //判断是否点赞----在redis中是否存在
        Boolean b = isLike(id);
        //是：-1
        if (b) {

            //将Mysql中的数据进行更新
            boolean success = update()
                    .setSql("liked=liked-1")
                    .eq("id", id)
                    .update();
            if (success) {
                //删除点赞
                stringRedisTemplate.opsForZSet().remove(key, userId.toString());

            }
        }
        //不是：+1
        else {
            //将Mysql中的数据进行更新
            boolean success = update()
                    .setSql("liked=liked+1")
                    .eq("id", id)
                    .update();
            if (success) {
                stringRedisTemplate.opsForZSet().add(key, userId.toString(),System.currentTimeMillis());
            }
        }
    }

    /**
     * 获取排行榜前5的用户
     * @param id
     * @return
     */
    public Object getUpTop5(Long id) {
        //从Rdis中获取前5名用户ID
        Set<String> range = stringRedisTemplate.opsForZSet().range(Key + id, 0, 4);
        if(range==null){
            return null;
        }
        //获取用户ID
        List<Long> list = range.stream()
                .map(Long::valueOf)
                .collect(Collectors.toList());
        // 从User表中由UserID得到具体的User列表
        List<User> users = userServiceImpl.listByIds(list);
        users.sort(Comparator.comparingInt(
                user-> list.indexOf(user.getId())
        ));
        //返回
        List<UserDTO> list1=new ArrayList<>();
        BeanUtils.copyProperties(users, list1);
        return Result.ok(list1);

    }
}
