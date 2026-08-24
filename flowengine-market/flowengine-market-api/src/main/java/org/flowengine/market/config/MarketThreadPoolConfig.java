package org.flowengine.market.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Market模块独立线程池配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块必须使用自定义独立线程池，禁止多模块共享线程池
 * - 核心参数按本模块并发量单独配置
 * - 拒绝策略使用 CallerRunsPolicy，避免任务丢失
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Configuration
public class MarketThreadPoolConfig {

    /**
     * Market模块业务线程池
     * 用于：高并发招标/课程/图书查询、统计计算等业务操作
     */
    @Bean("marketTaskExecutor")
    public ThreadPoolTaskExecutor marketTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(1000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("market-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Market模块异步线程池
     * 用于：阅读数递增、收藏统计等异步任务
     */
    @Bean("marketAsyncExecutor")
    public ThreadPoolTaskExecutor marketAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(30);
        executor.setThreadNamePrefix("market-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
