package org.flowengine.search.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Search模块独立线程池配置
 * 高性能隔离：禁止使用共享线程池
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
@EnableAsync
public class SearchThreadPoolConfig {

    /**
     * 搜索任务执行器
     * 用于异步保存搜索历史、更新热门统计等
     */
    @Bean("searchTaskExecutor")
    public ThreadPoolTaskExecutor searchTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(1000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("search-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("初始化Search模块任务执行器: core=8, max=16, queue=1000");
        return executor;
    }

    /**
     * 搜索批量处理执行器
     * 用于批量索引构建等重量级任务
     */
    @Bean("searchBatchExecutor")
    public ThreadPoolTaskExecutor searchBatchExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(120);
        executor.setThreadNamePrefix("search-batch-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        log.info("初始化Search模块批量执行器: core=4, max=8, queue=500");
        return executor;
    }
}
