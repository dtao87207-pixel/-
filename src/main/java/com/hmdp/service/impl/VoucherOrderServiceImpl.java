package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.IVoucherOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisIDWorker;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Slf4j
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {
    @Resource
    private SeckillVoucherServiceImpl seckillVoucherService;
    @Resource
    private RedisIDWorker redisIDWorker;
    @Autowired
    private StringRedisTemplate  stringRedisTemplate;
    @Autowired
    private RedissonClient redissonClient;

    //定义代理对象
    private IVoucherOrderService proxy;


    /**
     * 将Lua转换为可执行的类
     */
    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;
    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(
                new ClassPathResource("seckill.lua")
        );
        SECKILL_SCRIPT.setResultType(Long.class);
    }






    //创建线程池
    private static final ExecutorService SECKILL_ORDER_EXECUTOR= Executors .newSingleThreadExecutor();


    //定义线程的执行任务
    private class VoucherOrderHandler implements Runnable {

        public void run() {
            while (true) {
                //从阻塞队列中获取订单
                handlePendingList();
                try {
                    //使用Redis Stream获取消息
                    List<MapRecord<String, Object, Object>> list =
                            stringRedisTemplate.opsForStream().read(
                                    Consumer.from("g1", "c1"),
                                    StreamReadOptions.empty()
                                            .count(1)
                                            .block(Duration.ofSeconds(2)),
                                    StreamOffset.create(
                                            "stream.orders",
                                            ReadOffset.lastConsumed()
                                    )
                            );
                    //判断是否获取消息
                    if(list==null||list.isEmpty()){
                        continue;
                    }
                    //获取第一条消息
                    MapRecord<String, Object, Object> record = list.get(0);
                    //获取字段
                    Map<Object, Object> values = record.getValue();
                    //转换为Voucher对象
                    VoucherOrder voucherOrder= BeanUtil.fillBeanWithMap(
                            values,
                            new VoucherOrder(),
                            true
                    );
                    //处理订单
                    handlerVoucherOrder(voucherOrder);
                    //发送ACK
                    stringRedisTemplate.opsForStream().acknowledge("stream.orders","g1",record.getId());
                } catch (Exception e) {
                    log.error("订单处理异常", e);
                   handlePendingList();
                }
            }
        }

        private void handlePendingList() {
            while (true) {
                try{
                    //1.获取待确认消息
                    List<MapRecord<String, Object, Object>> list =
                            stringRedisTemplate.opsForStream().read(
                                    Consumer.from("g1", "c1"),
                                    StreamReadOptions.empty().count(1),
                                    StreamOffset.create(
                                            "stream.orders",
                                            ReadOffset.from("0")
                                    )
                            );
                    //如果为空,直接退出,去监听其他的新来的消息
                    if (list == null || list.isEmpty()) {
                        break;
                    }
                    // 3. 解析订单消息
                    MapRecord<String, Object, Object> record = list.get(0);

                    Map<Object, Object> values = record.getValue();

                    VoucherOrder voucherOrder = BeanUtil.fillBeanWithMap(
                            values, new VoucherOrder(), true
                    );

                    // 4. 重新执行下单业务
                    handlerVoucherOrder(voucherOrder);

                    // 5. ACK 消息确认
                    stringRedisTemplate.opsForStream()
                            .acknowledge(
                                    "stream.orders",
                                    "g1",
                                    record.getId()
                            );
                } catch (Exception e) {
                    log.error("处理待确认订单异常");
                    try {
                        Thread.sleep(100);
                    }catch (InterruptedException e1){
                        Thread.currentThread().interrupt();
                        return;
                    }
                }

            }
        }
    }
        //启动后台进程
        @PostConstruct
        public void init(){
            SECKILL_ORDER_EXECUTOR.submit(new VoucherOrderHandler());
        }

        private void handlerVoucherOrder(VoucherOrder voucherOrder) {
            //获取用户id
            Long userId = voucherOrder.getUserId();
            //获取分布式锁使用Redisson
            RLock lock = redissonClient.getLock("order" + userId);
        lock.lock();

        try {
           proxy.CreatedVoucherOrder(voucherOrder);
        } finally {
            lock.unlock();
        }
    }







    /**
     * Redis下的资格判断,预扣库存,以及订单生成
     * @param voucherId
     * @return
     * @throws InterruptedException
     */
    public Result getOrderId(Long voucherId) throws InterruptedException {
        //0.获取用户id
        Long userId = UserHolder.getUser().getId();
        //生成订单Id
        Long id =redisIDWorker.RedisId("order");
        //4.获取代理对象
        proxy=(IVoucherOrderService) AopContext.currentProxy();
        //1.执行Lua脚本
        Long execute = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(),
                userId.toString(),
                id.toString()
                );

        //2.判断秒杀资格
        int result = execute.intValue();
        if(result!=0){
            return Result.fail(result ==1?"库存不足":"不能重复下单");
        }
        //6.返回订单号
        return Result.ok(id);
    }

        @Transactional
    public void CreatedVoucherOrder(VoucherOrder voucherOrder){

        //由于是异步线程,所以不能够从Thread中获取了,而是从传入的对象获取
        Long userid = voucherOrder.getUserId();
            Long voucherId = voucherOrder.getVoucherId();

        Integer count = query().eq("user_id", userid).eq("voucher_id", voucherId).count();
        if(count > 0){
            return;
        }
        //4.扣减库存
        boolean success = seckillVoucherService.update()
                .setSql("stock=stock-1").eq("voucher_id", voucherId).gt("stock", 0)
                .update();
        if(!success){
            throw new RuntimeException("库存不足");
        }
        //保持到数据库
        if(!save(voucherOrder)){
            throw new RuntimeException("订单创建失败");
        }
    }

    //    /**
//     * 判断库存,时间,获取锁,调用下单方法
//     * @param voucherId
//     * @return
//     * @throws InterruptedException
//     */
//    public Result getOrderId(Long voucherId) throws InterruptedException {
//        //1.查询优惠券是否存在
//        SeckillVoucher voucher = seckillVoucherService.getById(voucherId);
//        //1.1不存在，返回失败
//        if(voucher == null){
//            return Result.fail("该优惠券不存在");
//        }
//        //2.1优惠券时间是否开始
//        LocalDateTime createTime = voucher.getBeginTime();
//        //2.1.1未开始，返回失败
//        if(createTime.isAfter(LocalDateTime.now())){
//            return Result.fail("优惠券时间还没开始");
//        }
//        //2.2优惠券是否结束
//        if(voucher.getEndTime().isBefore(LocalDateTime.now())){
//            return Result.fail("优惠券领取时间已截至");
//        }
//        //3判断优惠券库存是否充足
//        Integer stock = voucher.getStock();
//        //3.1不充足，返回失败
//        if(stock <1){
//            return Result.fail("该优惠券已领取完毕");
//        }
//        Long userid =UserHolder.getUser().getId();
//        //一人一单：
//            //这里需要注意的是在集群环境下synchronized的锁没有用，要使用分布式锁来进行控制
//        RLock lock = redissonClient.getLock("order" + userid);
//        boolean b = lock.tryLock(1,10,TimeUnit.SECONDS);
//        if(!b){
//            return Result.fail("一个用户只能领取一次");
//        }
//        try {
//            //二次代理
//            IVoucherOrderService proxy=
//                    (IVoucherOrderService) AopContext.currentProxy();
//            //返回订单id
//            return proxy.CreatedVoucherOrder(voucherId);
//        } finally {
//            lock.unlock();
//        }
//
//
//    }
//
//    /**
//     * 原子性下的判断重复购买,扣库存,生成订单
//     * @param
//     * @return
//     */
//    @Transactional
//    public Result CreatedVoucherOrder(Long voucherId){
        //判断当前用户是否领取过
//        Long userid = UserHolder.getUser().getId();
//        Integer count = query().eq("user_id", userid).eq("voucher_id", voucherId).count();
//        if(count > 0){
//            return Result.fail("当前账号的优惠券已被领取");
//        }
//        //4.扣减库存
//        boolean success = seckillVoucherService.update()
//                .setSql("stock=stock-1").eq("voucher_id", voucherId).gt("stock", 0)
//                .update();
//        if(!success){
//            return Result.fail("库存不足");
//        }
//        //创建订单
//        VoucherOrder voucherOrder = new VoucherOrder();
//        //4.1 设置订单id
//        long id = redisIDWorker.RedisId("order");
//        voucherOrder.setId(id);
//        //4.2 设置用户id
//        Long userID = UserHolder.getUser().getId();
//        voucherOrder.setUserId(userID);
//        //4.3 设置优惠券id
//        voucherOrder.setVoucherId(voucherId);
//        //保持到数据库
//
//        if(!save(voucherOrder)){
//            throw new RuntimeException("订单创建失败");
//        }
//        return Result.ok(id);
//    }




}
