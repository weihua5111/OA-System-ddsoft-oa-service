package org.flowengine.market.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 营销模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理营销活动高并发操作
 * - 适用于活动管理、优惠券管理、订单处理等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class MarketVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(MarketVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 活动管理虚拟线程池
     * - 适用：活动创建、活动上下线、活动规则配置
     * - 虚拟线程按需创建，支撑高并发活动操作
     */
    @Bean("marketActivityVirtualThreadPool")
    public ExecutorService marketActivityVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Market] 活动管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 优惠券管理虚拟线程池
     * - 适用：优惠券发放、优惠券核销、优惠券统计
     * - 虚拟线程按需创建
     */
    @Bean("marketCouponVirtualThreadPool")
    public ExecutorService marketCouponVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("market-coupon");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Market] 优惠券管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 订单处理虚拟线程池
     * - 适用：订单创建、订单支付、订单退款
     * - 虚拟线程按需创建
     */
    @Bean("marketOrderVirtualThreadPool")
    public ExecutorService marketOrderVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("market-order");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Market] 订单处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
