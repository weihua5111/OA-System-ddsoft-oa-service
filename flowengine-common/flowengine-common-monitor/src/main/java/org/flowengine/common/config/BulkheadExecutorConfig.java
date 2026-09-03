package org.flowengine.common.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 舱壁模式线程池配置
 *
 * <p>将不同优先级的任务隔离到不同的线程池，防止低优先级任务阻塞高优先级任务。
 * 这是舱壁模式(Bulkhead Pattern)的核心实现，通过物理隔离确保系统韧性。
 *
 * <p>三档优先级设计：
 * <ul>
 *   <li>HIGH: 高优先级任务（核心业务、实时响应）- CallerRunsPolicy 保证不丢失</li>
 *   <li>NORMAL: 普通优先级任务（常规业务）- AbortPolicy 快速失败</li>
 *   <li>LOW: 低优先级任务（后台任务、批处理）- DiscardPolicy 静默丢弃</li>
 * </ul>
 *
 * @see BulkheadProperties
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(BulkheadProperties.class)
@ConditionalOnProperty(prefix = "flowengine.bulkhead", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BulkheadExecutorConfig {

    private final BulkheadProperties properties;

    /**
     * 高优先级线程池
     * <p>
     * 特性：核心线程数多、最大线程数多、队列容量大、拒绝策略为CallerRunsPolicy
     * <ul>
     *   <li>CallerRunsPolicy: 调用者线程执行，确保任务不丢失，但可能短暂阻塞主线程</li>
     *   <li>适用于：实时审批、核心业务流程、高频查询等不可丢弃的任务</li>
     * </ul>
     *
     * @return 高优先级执行器
     */
    @Bean("highPriorityExecutor")
    @Primary
    public Executor highPriorityExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getHighCoreSize());
        executor.setMaxPoolSize(properties.getHighMaxSize());
        executor.setQueueCapacity(properties.getHighQueueCapacity());
        executor.setKeepAliveSeconds(properties.getHighKeepAliveSeconds());
        executor.setThreadNamePrefix(BulkheadExecutorConstants.HIGH_PRIORITY_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("初始化高优先级线程池: core={}, max={}, queue={}",
                properties.getHighCoreSize(), properties.getHighMaxSize(), properties.getHighQueueCapacity());
        return executor;
    }

    /**
     * 普通优先级线程池
     * <p>
     * 特性：核心线程数适中、队列容量适中、拒绝策略为AbortPolicy
     * <ul>
     *   <li>AbortPolicy: 抛出RejectedExecutionException，由上层处理</li>
     *   <li>适用于：常规业务处理、数据查询等标准任务</li>
     * </ul>
     *
     * @return 普通优先级执行器
     */
    @Bean("normalPriorityExecutor")
    public Executor normalPriorityExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getNormalCoreSize());
        executor.setMaxPoolSize(properties.getNormalMaxSize());
        executor.setQueueCapacity(properties.getNormalQueueCapacity());
        executor.setKeepAliveSeconds(properties.getNormalKeepAliveSeconds());
        executor.setThreadNamePrefix(BulkheadExecutorConstants.NORMAL_PRIORITY_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("初始化普通优先级线程池: core={}, max={}, queue={}",
                properties.getNormalCoreSize(), properties.getNormalMaxSize(), properties.getNormalQueueCapacity());
        return executor;
    }

    /**
     * 低优先级线程池
     * <p>
     * 特性：核心线程数少、队列容量大、超时时间短、拒绝策略为DiscardPolicy
     * <ul>
     *   <li>DiscardPolicy: 静默丢弃无法处理的任务，不抛异常</li>
     *   <li>适用于：日志处理、缓存刷新、统计报表等可延迟、可丢弃的任务</li>
     * </ul>
     *
     * @return 低优先级执行器
     */
    @Bean("lowPriorityExecutor")
    public Executor lowPriorityExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getLowCoreSize());
        executor.setMaxPoolSize(properties.getLowMaxSize());
        executor.setQueueCapacity(properties.getLowQueueCapacity());
        executor.setKeepAliveSeconds(properties.getLowKeepAliveSeconds());
        executor.setThreadNamePrefix(BulkheadExecutorConstants.LOW_PRIORITY_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("初始化低优先级线程池: core={}, max={}, queue={}",
                properties.getLowCoreSize(), properties.getLowMaxSize(), properties.getLowQueueCapacity());
        return executor;
    }

    // ==================== 全局默认异步线程池 ====================

    /**
     * 全局默认异步线程池
     * <p>
     * 特性：通用异步任务处理线程池，用于所有未显式指定执行器的 @Async 注解
     * <ul>
     *   <li>CallerRunsPolicy: 调用者线程执行，确保任务不丢失</li>
     *   <li>适用于：所有裸 @Async 注解的兜底执行器</li>
     * </ul>
     * <p>
     * 注意：推荐业务按需选择 highPriorityExecutor / normalPriorityExecutor / lowPriorityExecutor
     * 仅将此处作为所有未指定执行器 @Async 任务的全局兜底
     *
     * @return 全局默认执行器（Bean名称: taskExecutor，供 @Async 默认查找）
     */
    @Bean("taskExecutor")
    public Executor defaultTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getDefaultCoreSize());
        executor.setMaxPoolSize(properties.getDefaultMaxSize());
        executor.setQueueCapacity(properties.getDefaultQueueCapacity());
        executor.setKeepAliveSeconds(properties.getDefaultKeepAliveSeconds());
        executor.setThreadNamePrefix(BulkheadExecutorConstants.DEFAULT_PRIORITY_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        log.info("初始化全局默认异步线程池: core={}, max={}, queue={}",
                properties.getDefaultCoreSize(), properties.getDefaultMaxSize(), properties.getDefaultQueueCapacity());
        return executor;
    }
}
