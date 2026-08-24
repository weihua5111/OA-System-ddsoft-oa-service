package org.flowengine.oaproject.config.project;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.*;

/**
 * OA项目管理模块独立线程池配置
 * <p>
 * 高性能约束：
 * - 禁止使用Executors创建线程池
 * - 必须使用ThreadPoolExecutor自定义
 * - 核心线程数、最大线程数、队列容量必须合理配置
 * - 拒绝策略使用CallerRunsPolicy避免任务丢失
 *
 * @author 陈伟华
 */
@Configuration
public class OaProjectThreadPoolConfig {

    private static final Logger log = LoggerFactory.getLogger(OaProjectThreadPoolConfig.class);

    /** 核心线程数：IO密集型，使用公式 CPU核心数 + 1 */
    private static final int CORE_POOL_SIZE = Runtime.getRuntime().availableProcessors() + 1;

    /** 最大线程数：CPU核心数 * 2 */
    private static final int MAX_POOL_SIZE = CORE_POOL_SIZE * 2;

    /** 队列容量：1000，避免无限队列导致OOM */
    private static final int QUEUE_CAPACITY = 1000;

    /** 空闲存活时间：60秒 */
    private static final int KEEP_ALIVE_SECONDS = 60;

    /** 线程名前缀 */
    private static final String THREAD_NAME_PREFIX = "oaproject-pool-";

    /**
     * 项目管理模块主线程池
     * 用于：高并发接口处理、定时任务
     */
    @Bean("oaprojectTaskExecutor")
    public TaskExecutor oaprojectTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAX_POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setKeepAliveSeconds(KEEP_ALIVE_SECONDS);
        executor.setThreadNamePrefix(THREAD_NAME_PREFIX);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        // 拒绝策略：使用调用者线程执行，保证任务不丢失
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        log.info("[OaProject] 线程池初始化: core={}, max={}, queue={}",
                CORE_POOL_SIZE, MAX_POOL_SIZE, QUEUE_CAPACITY);
        return executor;
    }

    /**
     * 项目管理模块异步线程池
     * 用于：日志记录、消息发送、批量操作
     */
    @Bean("oaprojectAsyncExecutor")
    public ExecutorService oaprojectAsyncExecutor() {
        return new ThreadPoolExecutor(
                CORE_POOL_SIZE / 2,
                MAX_POOL_SIZE / 2,
                KEEP_ALIVE_SECONDS,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(QUEUE_CAPACITY / 2),
                new ThreadFactory() {
                    private int count = 0;

                    @Override
                    public Thread newThread(Runnable r) {
                        Thread thread = new Thread(r, THREAD_NAME_PREFIX + "async-" + count++);
                        thread.setDaemon(true);
                        return thread;
                    }
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    /**
     * 项目导出线程池（独立）
     * 用于：大数据量Excel导出，避免阻塞主线程池
     */
    @Bean("oaprojectExportExecutor")
    public ExecutorService oaprojectExportExecutor() {
        return new ThreadPoolExecutor(
                2,
                4,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(100),
                new ThreadFactory() {
                    private int count = 0;

                    @Override
                    public Thread newThread(Runnable r) {
                        Thread thread = new Thread(r, "oaproject-export-" + count++);
                        thread.setDaemon(true);
                        return thread;
                    }
                },
                // 拒绝策略：直接丢弃并记录日志
                new RejectedExecutionHandler() {
                    @Override
                    public void rejectedExecution(Runnable r, ThreadPoolExecutor executor) {
                        log.warn("[OaProject] 导出任务被拒绝，当前线程池状态: active={}, queue={}",
                                executor.getActiveCount(), executor.getQueue().size());
                    }
                }
        );
    }
}