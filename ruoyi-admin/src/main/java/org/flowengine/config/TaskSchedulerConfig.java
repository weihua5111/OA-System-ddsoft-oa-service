package org.flowengine.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 任务调度配置类。
 *
 * <p>提供定时任务所需的 ThreadPoolTaskScheduler Bean。
 *
 * @author 陈伟华
 */
@Configuration
public class TaskSchedulerConfig {

    /**
     * 创建定时任务调度器。
     *
     * @return ThreadPoolTaskScheduler 实例
     */
    @Bean
    public ThreadPoolTaskScheduler timingTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(10);
        scheduler.setThreadNamePrefix("timing-task-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(60);
        scheduler.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        return scheduler;
    }
}
