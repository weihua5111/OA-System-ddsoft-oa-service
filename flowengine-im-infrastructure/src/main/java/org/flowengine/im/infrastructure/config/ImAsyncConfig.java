package org.flowengine.im.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * IM消息异步推送线程池配置
 * <p>
 * 为 @Async 注解提供独立的线程池，避免阻塞主业务线程。
 *
 * @author FlowEngine
 * @date 2026-08-07
 */
@Slf4j
@Configuration
@EnableAsync
public class ImAsyncConfig {

    /**
     * IM消息推送专用线程池
     * <p>
     * 配置说明：
     * - corePoolSize: 核心线程数，根据服务器CPU核心数和消息量调整
     * - maxPoolSize: 最大线程数，处理突发消息
     * - queueCapacity: 队列容量，积压消息的缓冲
     * - keepAliveSeconds: 空闲线程回收时间
     * - threadNamePrefix: 线程名前缀，方便日志追踪
     * - rejectedExecutionHandler: 拒绝策略，记录告警日志
     */
    @Bean(name = "imPushExecutor")
    public Executor imPushExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        
        // 基础配置
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(1000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("im-push-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        
        // 拒绝策略：记录日志并使用调用者线程执行
        executor.setRejectedExecutionHandler(new RejectedExecutionHandler() {
            @Override
            public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
                log.warn("[IM-Async] 推送任务被拒绝，队列已满，核心={}, 活跃={}, 队列={}, 任务数={}",
                        e.getCorePoolSize(), e.getActiveCount(), 
                        e.getQueue().size(), e.getTaskCount());
                // 降级策略：在主线程执行（可能会阻塞，但不丢失消息）
                if (!e.isShutdown()) {
                    r.run();
                }
            }
        });
        
        executor.initialize();
        log.info("[IM-Async] IM推送线程池初始化完成: core={}, max={}, queue={}",
                executor.getCorePoolSize(), executor.getMaxPoolSize(), executor.getQueueCapacity());
        
        return executor;
    }
}
