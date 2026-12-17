package com.hmdp.controller;


import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Blog;
import com.hmdp.entity.BlogComments;
import com.hmdp.entity.User;
import com.hmdp.service.IBlogCommentsService;
import com.hmdp.service.IBlogService;
import com.hmdp.service.IUserService;
import com.hmdp.utils.SystemConstants;
import com.hmdp.utils.UserHolder;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@RestController
@RequestMapping("/blog")
public class BlogController {

    @Resource
    private IBlogService blogService;
    @Resource
    private IUserService userService;
    @Resource
    private IBlogCommentsService blogCommentsService;

    /**
     * 发布笔记
     * @param blog
     * @return
     */
    @PostMapping
    public Result saveBlog(@RequestBody Blog blog) {
        return blogService.saveWithBlog(blog);
    }


    /**
     * 获取笔记详情
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result queryBolgById(@PathVariable Long id) {
        //查询是否存在该笔记
        Blog blog = blogService.getById(id);
        if(blog == null) {
            return Result.fail("该笔记不存在");
        }
        //获取用户Id

        Long userId = blog.getUserId();
        //根据userid，查user表
        User user = userService.getById(userId);
        String nickName = user.getNickName();
        String icon = user.getIcon();

        blog.setIcon(icon);
        blog.setName(nickName);

        //是否点赞
        Boolean isLike = blogService.isLike(id);
        blog.setIsLike(isLike);
        //返回完整的blog对象
        return Result.ok(blog);
    }


    /**
     * 实现点赞功能
     * @param id
     * @return
     */
    @PutMapping("/like/{id}")
    public Result likeBlog(@PathVariable("id") Long id) {
        // 修改点赞数量
        blogService.updateWithId(id);
        return Result.ok();
    }

    @GetMapping("/of/me")
    public Result queryMyBlog(@RequestParam(value = "current", defaultValue = "1") Integer current) {
        // 获取登录用户
        UserDTO user = UserHolder.getUser();
        // 根据用户查询
        Page<Blog> page = blogService.query()
                .eq("user_id", user.getId()).page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        // 获取当前页数据
        List<Blog> records = page.getRecords();
        return Result.ok(records);
    }

    @GetMapping("/hot")
    public Result queryHotBlog(@RequestParam(value = "current", defaultValue = "1") Integer current) {
        // 根据用户查询
        Page<Blog> page = blogService.query()
                .orderByDesc("liked")
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        // 获取当前页数据
        List<Blog> records = page.getRecords();
        // 查询用户
        records.forEach(blog ->{
            Long userId = blog.getUserId();
            User user = userService.getById(userId);
            blog.setName(user.getNickName());
            blog.setIcon(user.getIcon());
        });
        return Result.ok(records);
    }

    /**
     * 开发点赞排行榜
     */
    @GetMapping("/likes/{id}")
    public Result queryLikeBlog(@PathVariable("id") Long id) {
        return blogService.getUpTop5(id);
    }


    /**
     * Feed流滚动分页代码开发
     */
    @GetMapping("/of/follow")
    public Result queryBlogOfFollow(@RequestParam("lastId") Long max,
                                    @RequestParam(value ="offset",defaultValue="0") Integer offset) {
        return blogService.quertBlogOfFollow(max,offset);
    }


}
