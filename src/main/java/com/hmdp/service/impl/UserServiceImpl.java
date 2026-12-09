package com.hmdp.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.entity.User;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RegexUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpSession;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    /**
     * 发送验证码
     * @param phone
     * @param session
     */
    public void sendCode(String phone, HttpSession session) throws Exception {
        //验证号码格式是否正确
        if(phone==null){
            throw new Exception("电话号码不能为空");
        }
        boolean phoneInvalid = RegexUtils.isPhoneInvalid(phone);
        if(!phoneInvalid){
            throw new Exception("电话号码的格式不正确");
        }
        //生成一个六位数的数字验证码
        String code = RandomUtil.randomNumbers(6);
        //将验证码保存至session
        session.setAttribute("code", code);
        //通过日志输出验证码，模拟短信发送
        log.debug("你的验证码为："+code);
        //返回操作成功

    }
}
