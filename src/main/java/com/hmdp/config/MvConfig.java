package com.hmdp.config;

import com.hmdp.utils.LoginInterceptor;
import com.hmdp.utils.RefreshTokenInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;



@Configuration
public class MvConfig implements WebMvcConfigurer {
    @Autowired
    private LoginInterceptor loginInterceptor;
    @Autowired
    private RefreshTokenInterceptor refreshTokenInterceptor;

    public void addInterceptors(InterceptorRegistry registry) {
        //注册拦截器
        registry.addInterceptor(refreshTokenInterceptor).order(0)
                .addPathPatterns("/**");
        registry.addInterceptor(loginInterceptor).order(1)
                .addPathPatterns("/**")
                .excludePathPatterns("/user/code","/user/login","/shop/**","/shop-type/**","/blog/hot","/voucher/**");
    }
}
