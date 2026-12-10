package com.hmdp.utils;

import cn.hutool.core.bean.BeanUtil;
import com.hmdp.dto.UserDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
public class RefreshTokenInterceptor implements HandlerInterceptor {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;


    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        //从前端获取token,不再判空
        String token=request.getHeader("authorization");
        if(token==null){
            return true;//直接返回，不再继续返回给前端401
        }
        //从redis中获取map对象
        String token_key="login_token:"+token;
        Map<Object, Object> map = stringRedisTemplate.opsForHash().entries(token_key);
        //判断是否为空
        if(map.isEmpty()){
            return true;//也是直接返回，不再进行下一阶段的操作
        }
        UserDTO userDTO= BeanUtil.fillBeanWithMap(
                map,
                new UserDTO(),
                false
        );
        //将UserDTO保存到UserHolder（即ThreadLocal),并放行
        UserHolder.saveUser(userDTO);
        //刷新token有效期
        stringRedisTemplate.expire(token_key,30, TimeUnit.MINUTES);
        return true;
    }



    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception ex) throws Exception {
        //请求结束后清除UserHolder中的数据
        UserHolder.removeUser();
    }
}
