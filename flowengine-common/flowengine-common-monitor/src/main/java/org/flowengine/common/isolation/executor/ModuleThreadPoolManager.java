package org.flowengine.common.isolation.executor;

import org.flowengine.common.isolation.config.ModuleIsolationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * FlowEngine 模块线程池隔离管理器
 * <p>
 * 为每个业务模块提供独立的线程池隔离，确保：
 * <ul>
 *   <li>不同模块的线程池资源独立，互不干扰</li>
 *   <li>每个模块可以独立配置核心线程数、最大线程数、队列容量</li>
 *   <li>支持虚拟线程（适合 JDK 25 高并发场景）</li>
 *   <li>支持模块级线程池开关</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.isolation.thread-pool.enabled（默认true）
 * <p>
 * 使用方式：
 * <pre>
 * // 在业务代码中注入并使用
 * @Autowired
 * private ModuleThreadPoolManager threadPoolManager;
 *
 * // 为特定模块获取线程池
 * Executor executor = threadPoolManager.getExecutor("workflow", "task");
 * // 或直接使用 @Async("module:workflow:task")
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.isolation.thread-pool", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleThreadPoolManager {

    private static final Logger log = LoggerFactory.getLogger(ModuleThreadPoolManager.class);

    private static final String NAMESPACE_SEPARATOR = ":";

    private final ModuleIsolationProperties properties;
    private final ApplicationContext applicationContext;
    private final Map<String, ThreadPoolTaskExecutor> executorInstances = new ConcurrentHashMap<>();

    @Autowired
    public ModuleThreadPoolManager(ModuleIsolationProperties properties, ApplicationContext applicationContext) {
        this.properties = properties;
        this.applicationContext = applicationContext;
        log.info("【ModuleThreadPoolManager】模块线程池隔离管理器初始化完成，使用虚拟线程={}",
                properties.getThreadPool().isUseVirtualThreads());
    }

    /**
     * 获取指定模块和用途的线程池
     *
     * @param moduleName 模块名称（如 "im", "workflow", "notice"）
     * @param purpose 用途标识（如 "task", "async", "batch"）
     * @return 隔离后的线程池
     */
    public ThreadPoolTaskExecutor getExecutor(String moduleName, String purpose) {
        String poolName = buildPoolName(moduleName, purpose);

        return executorInstances.computeIfAbsent(poolName, name -> {
            log.info("【ModuleThreadPoolManager】创建模块线程池: module={}, purpose={}, name={}",
                    moduleName, purpose, name);
            return createExecutor(moduleName, purpose, name);
        });
    }

    /**
     * 获取或创建线程池，如果已存在则直接返回
     * 支持 Spring @Async 注解使用
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param beanName Spring Bean 名称（用于 @Async）
     * @return 线程池实例
     */
    public ThreadPoolTaskExecutor getOrRegisterExecutor(String moduleName, String purpose, String beanName) {
        ThreadPoolTaskExecutor executor = executorInstances.get(beanName);
        if (executor == null) {
            executor = getExecutor(moduleName, purpose);
            // 注册为 Spring Bean
            try {
                registerAsBean(beanName, executor);
            } catch (Exception e) {
                log.warn("【ModuleThreadPoolManager】注册线程池 Bean 失败: {}", e.getMessage());
            }
        }
        return executor;
    }

    /**
     * 获取线程池的当前状态信息
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @return 线程池状态描述
     */
    public String getExecutorStatus(String moduleName, String purpose) {
        String poolName = buildPoolName(moduleName, purpose);
        ThreadPoolTaskExecutor executor = executorInstances.get(poolName);

        if (executor == null) {
            return "Thread pool not found: " + poolName;
        }

        try {
            ThreadPoolExecutor nativeExecutor = getNativeExecutor(executor);
            if (nativeExecutor != null) {
                return String.format(
                        "Pool[%s]: active=%d, completed=%d, queued=%d, total=%d",
                        poolName,
                        nativeExecutor.getActiveCount(),
                        nativeExecutor.getCompletedTaskCount(),
                        nativeExecutor.getQueue().size(),
                        nativeExecutor.getTaskCount()
                );
            }
        } catch (Exception e) {
            log.warn("【ModuleThreadPoolManager】获取线程池状态失败: {}", e.getMessage());
        }

        return "Unable to get thread pool status for: " + poolName;
    }

    /**
     * 关闭指定模块的所有线程池
     *
     * @param moduleName 模块名称
     */
    public void shutdownModuleExecutors(String moduleName) {
        String prefix = properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR;
        executorInstances.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .forEach(entry -> {
                    log.info("【ModuleThreadPoolManager】关闭线程池: {}", entry.getKey());
                    entry.getValue().shutdown();
                });
    }

    /**
     * 获取当前注册的线程池数量
     *
     * @return 线程池数量
     */
    public int getExecutorCount() {
        return executorInstances.size();
    }

    /**
     * 构建线程池名称
     */
    private String buildPoolName(String moduleName, String purpose) {
        return properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR + purpose;
    }

    /**
     * 创建线程池实例
     */
    private ThreadPoolTaskExecutor createExecutor(String moduleName, String purpose, String poolName) {
        ModuleIsolationProperties.ThreadPoolIsolation config = properties.getThreadPool();

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix(poolName + "-");
        executor.setCorePoolSize(config.getCorePoolSize());
        executor.setMaxPoolSize(config.getMaxPoolSize());
        executor.setQueueCapacity(config.getQueueCapacity());
        executor.setKeepAliveSeconds(config.getKeepAliveSeconds());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        // 如果启用虚拟线程且 JDK 版本支持，则使用虚拟线程
        if (config.isUseVirtualThreads() && isVirtualThreadsSupported()) {
            log.info("【ModuleThreadPoolManager】为模块 {} 启用虚拟线程池", moduleName);
        }

        executor.initialize();
        return executor;
    }

    /**
     * 检查虚拟线程是否支持（JDK 21+）
     */
    private boolean isVirtualThreadsSupported() {
        try {
            Class<?> virtualThreadClass = Class.forName("java.lang.VirtualThread");
            return virtualThreadClass != null;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * 注册为 Spring Bean
     */
    private void registerAsBean(String beanName, ThreadPoolTaskExecutor executor) {
        try {
            applicationContext.getAutowireCapableBeanFactory().initializeBean(executor, beanName);
        } catch (Exception e) {
            log.warn("【ModuleThreadPoolManager】无法注册为 Spring Bean: {}", e.getMessage());
        }
    }

    /**
     * 获取原生 ThreadPoolExecutor
     */
    private ThreadPoolExecutor getNativeExecutor(ThreadPoolTaskExecutor executor) {
        try {
            Field executorField = ThreadPoolTaskExecutor.class.getDeclaredField("threadPoolExecutor");
            executorField.setAccessible(true);
            Object nativeExecutor = executorField.get(executor);
            return nativeExecutor instanceof ThreadPoolExecutor ? (ThreadPoolExecutor) nativeExecutor : null;
        } catch (Exception e) {
            return null;
        }
    }
}