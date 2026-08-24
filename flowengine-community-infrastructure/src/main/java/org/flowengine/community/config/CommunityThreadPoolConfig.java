package org.flowengine.community.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 社区模块独立线程池配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块必须使用自定义独立线程池，禁止多模块共享线程池
 * - 核心参数按本模块并发量单独配置
 * - 拒绝策略使用CallerRunsPolicy，避免任务丢失
 * </p>
 * <p>
 * 配置开关：flowengine.community.threadpool.enabled（默认true）
 */
@AutoConfiguration
public class CommunityThreadPoolConfig {

    /**
     * 社区模块业务线程池
     * 用于：高并发文章查询、统计计算等业务操作
     */
    @Bean("communityTaskExecutor")
    public ThreadPoolTaskExecutor communityTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(1000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("community-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * 社区模块异步线程池
     * 用于：批量操作、日志记录、统计计算等异步任务
     */
    @Bean("communityAsyncExecutor")
    public ThreadPoolTaskExecutor communityAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(30);
        executor.setThreadNamePrefix("community-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
