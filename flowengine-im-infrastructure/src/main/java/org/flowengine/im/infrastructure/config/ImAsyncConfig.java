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
        
        // 拒绝策略：丢弃 + 告警 + 依托离线兜底
        // 说明：imPushExecutor 承载的是实时推送/审计写入等非关键实时任务；
        // 推送类消息在入队前已先落库/落离线队列（pushWithFallback 内部离线兜底），
        // 此处丢弃仅损失实时性，不丢消息本体；审计写入被拒时以 error 告警暴露缺口。
        executor.setRejectedExecutionHandler(new RejectedExecutionHandler() {
            @Override
            public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
                log.error("[IM-Async] 推送任务被拒绝并丢弃：队列已满，核心={}, 活跃={}, 队列={}, 任务数={}。"
                                + "丢失的是实时推送/审计写入（离线兜底由下游保障，审计缺口请关注）",
                        e.getCorePoolSize(), e.getActiveCount(),
                        e.getQueue().size(), e.getTaskCount());
            }
        });
        
        executor.initialize();
        log.info("[IM-Async] IM推送线程池初始化完成: core={}, max={}, queue={}",
                executor.getCorePoolSize(), executor.getMaxPoolSize(), executor.getQueueCapacity());
        
        return executor;
    }

    /**
     * 20261227-chenweihua：事务 Outbox 专用派发线程池。
     * 为什么不用 imPushExecutor：Outbox 承载审计与群成员未读等关键写入，队列满时必须由调用线程执行，
     * 绝不允许像 imPushExecutor 那样丢弃任务后靠离线兜底掩盖消息/审计缺口。
     */
    @Bean(name = "imOutboxExecutor")
    public Executor imOutboxExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(32);
        executor.setQueueCapacity(4000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("im-outbox-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
