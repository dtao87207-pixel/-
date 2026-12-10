package com.hmdp.utils;


import cn.hutool.core.bean.BeanUtil;
import com.hmdp.dto.UserDTO;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 编写登录拦截器
 * @session
 */
public class LoginInterceptor implements HandlerInterceptor {

    //构造器注入
    private final StringRedisTemplate stringRedisTemplate;

    public LoginInterceptor(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        //从前端获取token
        String token=request.getHeader("authorization");
        if(token==null){
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        //从redis中获取map对象
        String token_key="login_token:"+token;
        Map<Object, Object> map = stringRedisTemplate.opsForHash().entries(token_key);
        //判断是否为空
            if(map.isEmpty()){
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return false;
            }
        UserDTO userDTO= BeanUtil.fillBeanWithMap(
                map,
                new UserDTO(),
                false
        );
        //将UserDTO保存到UserHolder（即ThreadLocal),并放行
        UserHolder.saveUser(userDTO);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception ex) throws Exception {
        //请求结束后清除UserHolder中的数据
        UserHolder.removeUser();
    }



}
