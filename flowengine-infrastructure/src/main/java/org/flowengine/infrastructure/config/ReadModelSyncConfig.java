package org.flowengine.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 读模型同步线程池配置
 * <p>
 * 为 @Async 事件同步提供独立线程池，避免阻塞主业务线程。
 * 配置：IO密集型，适中线程数，有界队列，拒绝策略为 CallerRunsPolicy。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务107
 */
@Configuration
@EnableAsync
public class ReadModelSyncConfig {

    /**
     * 读模型同步专用线程池
     * <p>
     * 线程数配置说明：
     * - 核心线程：10（满足正常同步需求）
     * - 最大线程：50（突发情况下的扩展能力）
     * - 队列容量：500（有界队列，防止内存溢出）
     * - 拒绝策略：CallerRunsPolicy（由调用方线程执行，保证不丢失事件）
     */
    @Bean("readModelSyncExecutor")
    public Executor readModelSyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(60);
        executor.setThreadFactory(new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(1);

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "readmodel-sync-" + counter.getAndIncrement());
                t.setDaemon(false);
                return t;
            }
        });
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
