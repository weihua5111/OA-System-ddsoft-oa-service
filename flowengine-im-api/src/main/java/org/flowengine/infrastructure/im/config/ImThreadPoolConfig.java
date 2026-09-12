package org.flowengine.infrastructure.im.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM 模块线程池配置（虚拟线程工厂 + 饱和拒绝）。
 * <p>
 * 拒绝策略统一为「记录日志并 Abort」：避免 CallerRuns 把压力打回 Netty/HTTP 线程；
 * 调用方应捕获 {@link RejectedExecutionException} 并走离线/降级。
 */
@Configuration
public class ImThreadPoolConfig {
    private static final Logger log = LoggerFactory.getLogger(ImThreadPoolConfig.class);
    private static final AtomicLong COUNTER = new AtomicLong(0);
    private static final AtomicLong REJECTED = new AtomicLong(0);

    /** 饱和拒绝：打日志并抛异常，供上层写离线 / 指标 */
    static RejectedExecutionHandler rejectAndAbort(String poolName) {
        return (r, executor) -> {
            long n = REJECTED.incrementAndGet();
            log.warn("[IM] 线程池拒绝任务: pool={}, rejects={}, active={}, queue={}",
                    poolName, n, executor.getActiveCount(), executor.getQueue().size());
            throw new RejectedExecutionException("IM pool saturated: " + poolName);
        };
    }

    public static long getRejectedCount() {
        return REJECTED.get();
    }

    @Bean("imMessageExecutor")
    public ExecutorService imMessageExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-msg-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                50,
                200,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(2000),
                factory,
                rejectAndAbort("imMessageExecutor")
        );
        log.info("[IM] 消息发送线程池初始化完成: core={}, max={}, queue={}, reject=Abort",
                50, 200, 2000);
        return executor;
    }

    @Bean("imBroadcastExecutor")
    public ExecutorService imBroadcastExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-broadcast-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                30,
                100,
                120L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(1000),
                factory,
                rejectAndAbort("imBroadcastExecutor")
        );
        log.info("[IM] 广播消息线程池初始化完成: core={}, max={}, queue={}, reject=Abort",
                30, 100, 1000);
        return executor;
    }

    @Bean("imAsyncExecutor")
    public ExecutorService imAsyncExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-async-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                20,
                80,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(500),
                factory,
                rejectAndAbort("imAsyncExecutor")
        );
        log.info("[IM] 异步消息线程池初始化完成: core={}, max={}, queue={}, reject=Abort",
                20, 80, 500);
        return executor;
    }

    @Bean("imWebSocketExecutor")
    public ExecutorService imWebSocketExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-ws-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                10,
                50,
                30L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(200),
                factory,
                rejectAndAbort("imWebSocketExecutor")
        );
        log.info("[IM] WebSocket线程池初始化完成: core={}, max={}, queue={}, reject=Abort",
                10, 50, 200);
        return executor;
    }

    @Bean("imOfflineExecutor")
    public ExecutorService imOfflineExecutor() {
        ThreadFactory factory = Thread.ofVirtual()
                .name("im-offline-vt-", COUNTER.getAndIncrement())
                .factory();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                20,
                80,
                300L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(1000),
                factory,
                rejectAndAbort("imOfflineExecutor")
        );
        log.info("[IM] 离线消息线程池初始化完成: core={}, max={}, queue={}, reject=Abort",
                20, 80, 1000);
        return executor;
    }
}
