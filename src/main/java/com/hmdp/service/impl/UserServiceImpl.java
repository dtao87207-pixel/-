package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.LoginFormDTO;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.User;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RegexUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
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
        if(phoneInvalid){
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

    /**
     * 用户登录功能开发
     * @param loginForm
     * @param session
     */
    public void login(LoginFormDTO loginForm, HttpSession session) throws Exception {
        //校验手机号码，虽然在获取验证码的时候已经验证过了，但是登录中还是要验证，因为前端的请求是可以被修改的
        if(RegexUtils.isPhoneInvalid(loginForm.getPhone())){
            throw new Exception("手机号格式错误");
        }
        //获取session中得到验证码
        Object code = session.getAttribute("code");
        //校验前端发来的验证码和session中的是否一致
        String code1 = loginForm.getCode();
        if (code1==null||!code1.equals(code)) {
            throw  new Exception("验证码失效");
        }
        //根据手机号来看在数据库中找是否出现过，未出现就自动注册，使用Mybatis-plus
            //条件查询
            QueryWrapper<User> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("phone", loginForm.getPhone());
            User user = getOne(queryWrapper);
            //如果未注册，自动注册
            if(user==null){
                user=new User();
                user.setPhone(loginForm.getPhone());
                user.setNickName("user_"+RandomUtil.randomString(10));
                if(!save(user)){
                    throw new Exception("注册失败");
                }
            }
        //将用户信息保存到Session中（---为了让服务器在后续请求中知道当前用户是谁，识别和验证用户的身份
        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);
        session.setAttribute("user", userDTO);
    }
}
