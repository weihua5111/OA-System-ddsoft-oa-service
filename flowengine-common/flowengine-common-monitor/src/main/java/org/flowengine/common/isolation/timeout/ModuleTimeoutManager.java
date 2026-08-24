package org.flowengine.common.isolation.timeout;

import org.flowengine.common.isolation.config.ModuleIsolationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

/**
 * FlowEngine 模块超时管理器
 * <p>
 * 为每个业务模块提供独立的超时控制，确保：
 * <ul>
 *   <li>不同模块的超时配置独立，互不干扰</li>
 *   <li>支持配置超时时长和取消操作</li>
 *   <li>支持 Future 异步超时控制</li>
 *   <li>支持模块级超时开关</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.isolation.timeout.enabled（默认true）
 * <p>
 * 使用方式：
 * <pre>
 * // 在业务代码中注入并使用
 * @Autowired
 * private ModuleTimeoutManager timeoutManager;
 *
 * // 为特定模块执行带超时的操作
 * String result = timeoutManager.execute("workflow", "api", 3000, () -> {
 *     // 业务逻辑
 * });
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.isolation.timeout", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleTimeoutManager {

    private static final Logger log = LoggerFactory.getLogger(ModuleTimeoutManager.class);

    private static final String NAMESPACE_SEPARATOR = ":";

    private final ModuleIsolationProperties properties;
    private final Map<String, TimeoutConfig> timeoutConfigs = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduledExecutorService;

    @Autowired
    public ModuleTimeoutManager(ModuleIsolationProperties properties) {
        this.properties = properties;
        this.scheduledExecutorService = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "timeout-manager-executor");
            t.setDaemon(true);
            return t;
        });
        log.info("【ModuleTimeoutManager】模块超时管理器初始化完成");
    }

    /**
     * 执行带超时控制的操作
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param operation 要执行的操作
     * @param <T> 返回值类型
     * @return 操作结果
     * @throws java.util.concurrent.TimeoutException 如果操作超时
     */
    public <T> T execute(String moduleName, String purpose, Supplier<T> operation) throws java.util.concurrent.TimeoutException {
        TimeoutConfig config = getTimeoutConfig(moduleName, purpose);
        return executeWithTimeout(operation, config.timeoutMs, moduleName);
    }

    /**
     * 执行带超时控制的操作（指定超时时间）
     *
     * @param operation 要执行的操作
     * @param timeoutMs 超时时间（毫秒）
     * @param moduleName 模块名称（用于日志）
     * @param <T> 返回值类型
     * @return 操作结果
     * @throws java.util.concurrent.TimeoutException 如果操作超时
     */
    public <T> T executeWithTimeout(Supplier<T> operation, long timeoutMs, String moduleName) throws java.util.concurrent.TimeoutException {
        Future<T> future = scheduledExecutorService.submit(() -> operation.get());
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.warn("【ModuleTimeoutManager】模块 {} 操作超时: {}ms", moduleName, timeoutMs);
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw new RuntimeException("操作被中断", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException) {
                throw (RuntimeException) e.getCause();
            }
            throw new RuntimeException("操作执行失败", e.getCause());
        }
    }

    /**
     * 执行带超时控制的异步操作
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param supplier 异步操作
     * @param <T> 返回值类型
     * @return CompletableFuture
     */
    public <T> CompletableFuture<T> executeFuture(String moduleName, String purpose, Supplier<T> supplier) {
        TimeoutConfig config = getTimeoutConfig(moduleName, purpose);
        CompletableFuture<T> future = new CompletableFuture<>();

        // 提交异步任务
        scheduledExecutorService.submit(() -> {
            try {
                T result = supplier.get();
                future.complete(result);
            } catch (Exception e) {
                future.completeExceptionally(e);
            }
        });

        // 添加超时
        scheduledExecutorService.schedule(() -> {
            if (!future.isDone()) {
                future.completeExceptionally(new TimeoutException("操作超时: " + config.timeoutMs + "ms"));
            }
        }, config.timeoutMs, TimeUnit.MILLISECONDS);

        return future;
    }

    /**
     * 获取超时配置
     */
    public TimeoutConfig getTimeoutConfig(String moduleName, String purpose) {
        String configName = buildConfigName(moduleName, purpose);
        return timeoutConfigs.computeIfAbsent(configName, name -> new TimeoutConfig(3000, true));
    }

    /**
     * 设置超时配置
     */
    public void setTimeoutConfig(String moduleName, String purpose, TimeoutConfig config) {
        String configName = buildConfigName(moduleName, purpose);
        timeoutConfigs.put(configName, config);
    }

    /**
     * 重置指定模块的所有超时配置
     */
    public void resetModuleTimeouts(String moduleName) {
        String prefix = properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR;
        timeoutConfigs.entrySet().removeIf(entry -> entry.getKey().startsWith(prefix));
    }

    /**
     * 获取当前注册的超时配置数量
     */
    public int getTimeoutConfigCount() {
        return timeoutConfigs.size();
    }

    /**
     * 构建配置名称
     */
    private String buildConfigName(String moduleName, String purpose) {
        return properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR + purpose;
    }

    /**
     * 超时配置类
     */
    public static class TimeoutConfig {
        public final long timeoutMs;
        public final boolean cancelOnTimeout;

        public TimeoutConfig(long timeoutMs) {
            this(timeoutMs, true);
        }

        public TimeoutConfig(long timeoutMs, boolean cancelOnTimeout) {
            this.timeoutMs = timeoutMs;
            this.cancelOnTimeout = cancelOnTimeout;
        }
    }
}