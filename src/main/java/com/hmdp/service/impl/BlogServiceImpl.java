package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.hmdp.dto.Result;
import com.hmdp.dto.ScrollResult;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Blog;
import com.hmdp.entity.Follow;
import com.hmdp.entity.User;
import com.hmdp.mapper.BlogMapper;
import com.hmdp.service.IBlogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.UserHolder;
import org.apache.tomcat.jni.Local;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDate;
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
    //构建FReed Key
    private static final String FEED_KEY = "feed:";
    @Autowired
    private FollowServiceImpl followServiceImpl;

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
     *
     * @param id
     * @return
     */
    public Result getUpTop5(Long id) {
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

        //排序
        users.sort(Comparator.comparingInt(
                user-> list.indexOf(user.getId())
        ));
        //返回
        List<UserDTO> list1=BeanUtil.copyToList(users, UserDTO.class);
        return Result.ok(list1);

    }

    /**
     * 发布笔记
     * @param blog
     * @return
     */
    public Result saveWithBlog(Blog blog) {
        //获取用户ID
        Long userId = UserHolder.getUser().getId();
        blog.setUserId(userId);
        //保存到数据库
        save(blog);
        //接下来时推送功能

        //查询当前达人的所有粉丝
        List<Follow> followUserId = followServiceImpl.query()
                .eq("follow_user_id", userId)
                .list();

        //遍历所有粉丝，给所有粉丝写入收件箱
        for(Follow list:followUserId){
            stringRedisTemplate.opsForZSet().add(FEED_KEY+list.getUserId(),blog.getId().toString(),System.currentTimeMillis());
        }
        return Result.ok(blog.getId());
    }
    /**
     * Feed流动分页代码开发
     */
    @Override
    public Result quertBlogOfFollow(Long max, Integer offset) {
        //1.获取当前用户的收件箱
        Long userId = UserHolder.getUser().getId();
        String key=FEED_KEY+userId;

        //2.通过Redis进行滚动查询
        Set<ZSetOperations.TypedTuple<String>> typedTuples = stringRedisTemplate.opsForZSet().reverseRangeByScoreWithScores(key, 0, max, offset, 2);
        if(typedTuples==null|| typedTuples.isEmpty()){
            return null;
        }


        //3.解析数据并计算下一次分页参数
        List<Long> ids=new ArrayList<>();
        long minTime=0;//保存本次查询最小时间戳
        int os=0;//下一页偏移量
        for(ZSetOperations.TypedTuple<String> tuple:typedTuples){
            //获取笔记id
            ids.add(Long.valueOf(tuple.getValue()));
            //获取时间戳
            long time=tuple.getScore().longValue();

            //计算最小时间戳
            if(minTime ==time){
                os++;
            }else{
                minTime=time;
                os=1;
            }
        }
        //判断本次查询结果是否与前端传入的数据一致，如果一致则累加
        if(minTime==max){
            os+=offset;
        }

        //4.批量查询Mysql并恢复排序
        List<Blog> blogs = listByIds(ids);
        blogs.sort(Comparator.comparing(
                blog->ids.indexOf((blog.getId()))
        ));

        //补充笔记的额外信息，包括笔记的姓名，图像，点赞
        for(Blog blog:blogs){
            User user=userServiceImpl.getById(blog.getUserId());
            if(user!=null){
                blog.setName(user.getNickName());
                blog.setIcon(user.getIcon());
            }
            blog.setIsLike(isLike(blog.getId()));
        }

        //封装滚动分页结果并返回到前端
        ScrollResult scrollResult = new ScrollResult();
        scrollResult.setList(blogs);
        scrollResult.setOffset(os);
        scrollResult.setMinTime(minTime);
        return Result.ok(scrollResult);
    }
}
