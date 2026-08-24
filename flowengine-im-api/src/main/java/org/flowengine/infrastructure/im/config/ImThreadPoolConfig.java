package org.flowengine.infrastructure.im.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM模块线程池配置 - 基于JDK 25 虚拟线程
 * <p>
 * 虚拟线程优势：
 * - 虚拟线程占用约1KB栈空间（vs传统线程约1MB栈）
 * - 极大减少内存占用
 * - 提高并发能力
 * - 避免OOM
 *
 * 线程池类型：
 * - 消息发送线程池: 高优先级任务
 * - 广播消息线程池：批量推送
 * - 异步消息线程池：异步处理
 * - WebSocket线程池：长连接处理
 * - 离线消息线程池：IO密集型任务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Configuration
public class ImThreadPoolConfig {
    private static final Logger log = LoggerFactory.getLogger(ImThreadPoolConfig.class);
    private static final AtomicLong COUNTER = new AtomicLong(0);

    /**
     * IM消息发送线程池 - 虚拟线程
     * 适用于高并发消息发送的异步处理场景
     */
    @Bean("imMessageExecutor")
    public ExecutorService imMessageExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-msg-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                50,    // 核心线程数
                200,   // 最大线程数
                60L, TimeUnit.SECONDS,   // 空闲线程存活时间
                new LinkedBlockingQueue<>(2000),  // 队列容量
                factory,
                new ThreadPoolExecutor.CallerRunsPolicy()  // 拒绝策略
        );
        log.info("[IM] 消息发送线程池初始化完成: core={}, max={}, queue={}",
                50, 200, 2000);
        return executor;
    }

    /**
     * IM广播消息线程池 - 虚拟线程
     * 适用于群发消息等批量处理场景
     */
    @Bean("imBroadcastExecutor")
    public ExecutorService imBroadcastExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-broadcast-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                30,    // 核心线程数
                100,   // 最大线程数
                120L, TimeUnit.SECONDS,  // 空闲线程存活时间
                new LinkedBlockingQueue<>(1000),  // 队列容量
                factory,
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        log.info("[IM] 广播消息线程池初始化完成: core={}, max={}, queue={}",
                30, 100, 1000);
        return executor;
    }

    /**
     * IM异步消息线程池 - 虚拟线程
     * 适用于异步消息处理、消息存储等IO密集型任务
     */
    @Bean("imAsyncExecutor")
    public ExecutorService imAsyncExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-async-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                20,    // 核心线程数
                80,    // 最大线程数
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(500),  // 队列容量
                factory,
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        log.info("[IM] 异步消息线程池初始化完成: core={}, max={}, queue={}",
                20, 80, 500);
        return executor;
    }

    /**
     * IM WebSocket虚拟线程池 - 虚拟线程
     * 适用于WebSocket长连接心跳检测、连接管理等轻量任务
     */
    @Bean("imWebSocketExecutor")
    public ExecutorService imWebSocketExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-ws-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                10,    // 核心线程数
                50,    // 最大线程数
                30L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(200),  // 队列容量
                factory,
                new ThreadPoolExecutor.AbortPolicy()  // WebSocket拒绝策略
        );
        log.info("[IM] WebSocket线程池初始化完成: core={}, max={}, queue={}",
                10, 50, 200);
        return executor;
    }

    /**
     * IM离线消息线程池 - 虚拟线程
     * 适用于消息持久化、离线消息处理等需要长时间等待的任务
     */
    @Bean("imOfflineExecutor")
    public ExecutorService imOfflineExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-offline-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                20,    // 核心线程数
                80,    // 最大线程数
                300L, TimeUnit.SECONDS,  // 较长的空闲时间
                new LinkedBlockingQueue<>(1000),  // 队列容量
                factory,
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        log.info("[IM] 离线消息线程池初始化完成: core={}, max={}, queue={}",
                20, 80, 1000);
        return executor;
    }
}
