package org.flowengine.common.isolation.retry;

import org.flowengine.common.isolation.config.ModuleIsolationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * FlowEngine 模块重试管理器
 * <p>
 * 为每个业务模块提供独立的重试策略，确保：
 * <ul>
 *   <li>不同模块的重试策略独立，互不干扰</li>
 *   <li>支持配置最大重试次数、等待间隔、异常类型等</li>
 *   <li>支持指数退避策略</li>
 *   <li>支持模块级重试开关</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.isolation.retry.enabled（默认true）
 * <p>
 * 使用方式：
 * <pre>
 * // 在业务代码中注入并使用
 * @Autowired
 * private ModuleRetryManager retryManager;
 *
 * // 为特定模块执行带重试的操作
 * String result = retryManager.execute("workflow", "api", () -> {
 *     // 业务逻辑
 * });
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.isolation.retry", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleRetryManager {

    private static final Logger log = LoggerFactory.getLogger(ModuleRetryManager.class);

    private static final String NAMESPACE_SEPARATOR = ":";

    private final ModuleIsolationProperties properties;
    private final Map<String, RetryConfig> retryConfigs = new ConcurrentHashMap<>();

    @Autowired
    public ModuleRetryManager(ModuleIsolationProperties properties) {
        this.properties = properties;
        log.info("【ModuleRetryManager】模块重试管理器初始化完成");
    }

    /**
     * 执行带重试的操作
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param operation 要执行的操作
     * @param <T> 返回值类型
     * @return 操作结果
     */
    public <T> T execute(String moduleName, String purpose, java.util.function.Supplier<T> operation) {
        RetryConfig config = getRetryConfig(moduleName, purpose);
        int attempts = 0;
        Exception lastException = null;

        while (attempts < config.maxAttempts) {
            try {
                attempts++;
                return operation.get();
            } catch (Exception e) {
                lastException = e;
                if (!config.shouldRetry(e)) {
                    throw e;
                }
                if (attempts < config.maxAttempts) {
                    long waitTime = calculateWaitTime(attempts, config);
                    log.warn("【ModuleRetryManager】模块 {} 重试失败，{}ms 后重试第 {} 次: {}",
                            moduleName, waitTime, attempts + 1, e.getMessage());
                    try {
                        Thread.sleep(waitTime);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("重试被中断", ie);
                    }
                }
            }
        }
        throw new RuntimeException("重试次数耗尽", lastException);
    }

    /**
     * 执行带重试的操作（无返回值）
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param operation 要执行的操作
     */
    public void executeVoid(String moduleName, String purpose, Runnable operation) {
        execute(moduleName, purpose, () -> {
            operation.run();
            return null;
        });
    }

    /**
     * 获取重试配置
     */
    public RetryConfig getRetryConfig(String moduleName, String purpose) {
        String configName = buildConfigName(moduleName, purpose);
        return retryConfigs.computeIfAbsent(configName, name -> new RetryConfig(3, 500));
    }

    /**
     * 设置重试配置
     */
    public void setRetryConfig(String moduleName, String purpose, RetryConfig config) {
        String configName = buildConfigName(moduleName, purpose);
        retryConfigs.put(configName, config);
    }

    /**
     * 计算等待时间（支持指数退避）
     */
    private long calculateWaitTime(int attempt, RetryConfig config) {
        long baseWait = config.waitIntervalMs;
        if (config.exponentialBackoff) {
            return baseWait * (1L << Math.min(attempt - 1, 5));  // 指数退避，最大 32 倍
        }
        return baseWait;
    }

    /**
     * 构建配置名称
     */
    private String buildConfigName(String moduleName, String purpose) {
        return properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR + purpose;
    }

    /**
     * 重试配置类
     */
    public static class RetryConfig {
        public final int maxAttempts;
        public final long waitIntervalMs;
        public final boolean exponentialBackoff;
        public final Class<?>[] retryExceptions;
        public final Class<?>[] ignoreExceptions;

        public RetryConfig(int maxAttempts, long waitIntervalMs) {
            this(maxAttempts, waitIntervalMs, false, new Class[]{Exception.class}, new Class[]{});
        }

        public RetryConfig(int maxAttempts, long waitIntervalMs, boolean exponentialBackoff,
                          Class<?>[] retryExceptions, Class<?>[] ignoreExceptions) {
            this.maxAttempts = maxAttempts;
            this.waitIntervalMs = waitIntervalMs;
            this.exponentialBackoff = exponentialBackoff;
            this.retryExceptions = retryExceptions;
            this.ignoreExceptions = ignoreExceptions;
        }

        public boolean shouldRetry(Exception e) {
            for (Class<?> ignoreEx : ignoreExceptions) {
                if (ignoreEx.isInstance(e)) {
                    return false;
                }
            }
            for (Class<?> retryEx : retryExceptions) {
                if (retryEx.isInstance(e)) {
                    return true;
                }
            }
            return false;
        }
    }
}