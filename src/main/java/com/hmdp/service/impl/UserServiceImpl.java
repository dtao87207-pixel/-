package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.LoginFormDTO;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.User;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RegexUtils;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.BitFieldSubCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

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

    @Resource
    private StringRedisTemplate stringRedisTemplate;//注入redis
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
        //将验证码保存至redis
        String key="login_code:"+phone;
        stringRedisTemplate.opsForValue().set(key,code,1, TimeUnit.MINUTES);
        //通过日志输出验证码，模拟短信发送
        log.debug("你的验证码为："+code);
        //返回操作成功
    }

    /**
     * 用户登录功能开发
     *
     * @param loginForm
     * @param session
     * @return
     */
    public String login(LoginFormDTO loginForm, HttpSession session) throws Exception {
        //校验手机号码，虽然在获取验证码的时候已经验证过了，但是登录中还是要验证，因为前端的请求是可以被修改的
        if(RegexUtils.isPhoneInvalid(loginForm.getPhone())){
            throw new Exception("手机号格式错误");
        }
        //获取redis中得到验证码
        String key="login_code:"+loginForm.getPhone();
        Object code = stringRedisTemplate.opsForValue().get(key);
        //校验前端发来的验证码和redis中的是否一致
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
        //将用户信息保存到Redis中（---为了让服务器在后续请求中知道当前用户是谁，识别和验证用户的身份
            //这里是利用哈希进行存储

            UserDTO userDTO =BeanUtil.copyProperties(user,UserDTO.class);
            //要将UserDTO 转换为Map---- 使用Bean,同时还要将hash中的子和值都转换为字符串
            Map<String,Object> map = BeanUtil.beanToMap(
                    userDTO,
                    new HashMap<>(),
                    CopyOptions.create()
                            .setIgnoreNullValue(true)
                            .setFieldValueEditor(
                                    (fieldName,fieldValue)->fieldValue.toString()
                            )
            );
            String token = UUID.randomUUID().toString().replaceAll("-","");
            String tokenKey="login_token:"+token;
            stringRedisTemplate.opsForHash().putAll(tokenKey,map);
            stringRedisTemplate.expire(tokenKey, 30, TimeUnit.MINUTES);
        return token;
    }

    /**
     * 签到功能
     * @return
     */
    public Result sign(){
        Long userId = UserHolder.getUser().getId();
        //获取当前日期
        LocalDateTime now = LocalDateTime.now();
        //获取当前年月
        String date = now.format(DateTimeFormatter.ofPattern("yyyyMM"));
        //获取今天是本月第几天
        int dayOfMonth = now.getDayOfMonth();
        //计算偏移量
        int offset=dayOfMonth-1;
        //拼接Redis key
        String key="sign:"+userId+date;
        //操作BitMap
        stringRedisTemplate.opsForValue().setBit(key, offset, true);
        return Result.ok();
    }


    /**
     * 统计连续签到次数
     * @return
     */
    public Result signCount() {
        int count=0;
        Long userId = UserHolder.getUser().getId();
        //获取当前日期
        LocalDateTime now = LocalDateTime.now();
        //获取当前年月
        String date = now.format(DateTimeFormatter.ofPattern("yyyyMM"));
        //获取今天是本月第几天
        int dayOfMonth = now.getDayOfMonth();

        String key="sign:"+userId+date;
        //使用bitfileld获取签到记录
        List<Long> result = stringRedisTemplate.opsForValue().bitField(
                key,
                BitFieldSubCommands.create()
                        .get(BitFieldSubCommands.BitFieldType
                                .unsigned(dayOfMonth))
                        .valueAt(0)
        );
        if(result==null||result.isEmpty()){
            return  Result.ok();
        }
        Long num=result.get(0);
        if(num==null||num==0){
            return  Result.ok();
        }
        while ((num&1)==1) {
            count++;
            num=num>>>1;
        }
        return  Result.ok(count);
    }
}
