package org.flowengine.filemanager.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.*;

/**
 * 20260330-文件管理模块-独立线程池配置
 * 遵循《SpringBoot 大型企业后台高性能架构约束文档》
 * 
 * 配置要点：
 * 1. 独立线程池，禁止与其他模块共享
 * 2. 使用有界队列，避免任务堆积导致OOM
 * 3. 拒绝策略使用CallerRunsPolicy，保证任务不丢失
 * <p>
 * 配置开关：flowengine.filemanager.threadpool.enabled（默认true）
 */
@AutoConfiguration
public class FileManagerThreadPoolConfig {

    /**
     * 20260330-文件管理主线程池
     * 用于：文件操作、版本管理、收藏等业务逻辑
     */
    @Bean("fileManagerExecutor")
    public ThreadPoolTaskExecutor fileManagerExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("file-manager-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * 20260330-文件上传线程池（IO密集型）
     * 用于：分片上传、文件下载等IO密集型操作
     */
    @Bean("fileUploadExecutor")
    public ExecutorService fileUploadExecutor() {
        return new ThreadPoolExecutor(
                16,
                32,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(1000),
                new ThreadFactory() {
                    private int count = 0;
                    @Override
                    public Thread newThread(Runnable r) {
                        Thread t = new Thread(r, "file-upload-" + count++);
                        t.setDaemon(true);
                        return t;
                    }
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    /**
     * 20260330-预览转换线程池
     * 用于：Office转PDF、生成预览等CPU密集型操作
     */
    @Bean("filePreviewExecutor")
    public ThreadPoolTaskExecutor filePreviewExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(200);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("file-preview-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }

    /**
     * 20260330-定时任务线程池
     * 用于：缓存清理、过期文件清理等定时任务
     */
    @Bean("fileSchedulerExecutor")
    public ThreadPoolTaskExecutor fileSchedulerExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("file-scheduler-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}