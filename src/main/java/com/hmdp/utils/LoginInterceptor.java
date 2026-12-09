package com.hmdp.utils;


import com.hmdp.dto.UserDTO;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * 编写登录拦截器
 * @session
 */
public class LoginInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        //获取当前请求的对应的session
        HttpSession session= request.getSession(false);
            //判断是否为空
            if(session==null){
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return false;
            }
        //读取之前用户登录时的user
        Object user = session.getAttribute("user");
        //如果用户不存在，设置HTTP状态码为401，并拦截请求
        if(user == null){
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return  false;
        }
        //如果存在，将UserDTO保存到UserHolder（即ThreadLocal),并放行
        UserDTO userDTO = (UserDTO)user;
        UserHolder.saveUser(userDTO);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception ex) throws Exception {
        //请求结束后清除UserHolder中的数据
        UserHolder.removeUser();
    }



}
