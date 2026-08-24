package org.flowengine.common.isolation.ratelimit;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import org.flowengine.common.isolation.config.ModuleIsolationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FlowEngine 模块限流器隔离管理器
 * <p>
 * 为每个业务模块提供独立的限流器隔离，确保：
 * <ul>
 *   <li>不同模块的限流器独立，互不干扰</li>
 *   <li>每个模块可以独立配置限流率和突发容量</li>
 *   <li>支持模块级限流开关和超时配置</li>
 *   <li>与 Resilience4j 深度集成</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.isolation.rate-limiter.enabled（默认true）
 * <p>
 * 使用方式：
 * <pre>
 * // 在业务代码中注入并使用
 * @Autowired
 * private ModuleRateLimiterManager rateLimiterManager;
 *
 * // 为特定模块获取限流器
 * RateLimiter rateLimiter = rateLimiterManager.getRateLimiter("im", "api");
 *
 * // 使用限流器保护方法
 * Supplier<String> guardedSupplier = RateLimiter.decorateSupplier(rateLimiter, () -> {
 *     // 业务逻辑
 * });
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.isolation.rate-limiter", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleRateLimiterManager {

    private static final Logger log = LoggerFactory.getLogger(ModuleRateLimiterManager.class);

    private static final String NAMESPACE_SEPARATOR = ":";

    private final ModuleIsolationProperties properties;
    private final Map<String, RateLimiter> rateLimiterInstances = new ConcurrentHashMap<>();

    @Autowired
    public ModuleRateLimiterManager(ModuleIsolationProperties properties) {
        this.properties = properties;
        log.info("【ModuleRateLimiterManager】模块限流器隔离管理器初始化完成，默认限流率={}/s",
                properties.getRateLimiter().getDefaultRate());
    }

    /**
     * 获取指定模块和用途的限流器
     *
     * @param moduleName 模块名称（如 "im", "workflow", "notice"）
     * @param purpose 用途标识（如 "api", "task", "batch"）
     * @return 隔离后的限流器
     */
    public RateLimiter getRateLimiter(String moduleName, String purpose) {
        String rateLimiterName = buildRateLimiterName(moduleName, purpose);

        return rateLimiterInstances.computeIfAbsent(rateLimiterName, name -> {
            log.info("【ModuleRateLimiterManager】创建模块限流器: module={}, purpose={}, name={}",
                    moduleName, purpose, name);
            return createRateLimiter(moduleName, purpose, name);
        });
    }

    /**
     * 获取指定模块的默认限流器
     *
     * @param moduleName 模块名称
     * @return 隔离后的限流器
     */
    public RateLimiter getModuleRateLimiter(String moduleName) {
        return getRateLimiter(moduleName, "default");
    }

    /**
     * 执行受保护的操作，自动等待获取许可
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param operation 要执行的操作
     * @param <T> 返回值类型
     * @return 操作结果
     * @throws io.github.resilience4j.ratelimiter.RequestNotPermitted 如果限流被拒绝
     */
    public <T> T execute(String moduleName, String purpose, java.util.function.Supplier<T> operation) {
        RateLimiter rateLimiter = getRateLimiter(moduleName, purpose);
        // Resilience4j 2.x: 使用 decorateSupplier 装饰器模式
        return io.github.resilience4j.ratelimiter.RateLimiter.decorateSupplier(rateLimiter, operation).get();
    }

    /**
     * 执行受保护的操作，自动等待获取许可（无返回值）
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @param operation 要执行的操作
     */
    public void executeVoid(String moduleName, String purpose, Runnable operation) {
        RateLimiter rateLimiter = getRateLimiter(moduleName, purpose);
        rateLimiter.executeRunnable(operation);
    }

    /**
     * 获取限流器的当前状态
     *
     * @param moduleName 模块名称
     * @param purpose 用途标识
     * @return 限流器状态描述
     */
    public RateLimiterState getState(String moduleName, String purpose) {
        String rateLimiterName = buildRateLimiterName(moduleName, purpose);
        RateLimiter rateLimiter = rateLimiterInstances.get(rateLimiterName);

        if (rateLimiter == null) {
            return new RateLimiterState(rateLimiterName, false, 0, 0);
        }

        RateLimiterConfig config = rateLimiter.getRateLimiterConfig();
        return new RateLimiterState(
                rateLimiterName,
                true,
                config.getLimitForPeriod(),
                config.getLimitRefreshPeriod().toSeconds()
        );
    }

    /**
     * 获取当前注册的限流器数量
     *
     * @return 限流器数量
     */
    public int getRateLimiterCount() {
        return rateLimiterInstances.size();
    }

    /**
     * 关闭指定模块的所有限流器
     *
     * @param moduleName 模块名称
     */
    public void shutdownModuleRateLimiters(String moduleName) {
        String prefix = properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR;
        rateLimiterInstances.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .forEach(entry -> {
                    log.info("【ModuleRateLimiterManager】关闭限流器: {}", entry.getKey());
                    // RateLimiter 不需要显式关闭，只需要移除引用
                });
        // 移除匹配的前缀键
        rateLimiterInstances.keySet().removeIf(key -> key.startsWith(prefix));
    }

    /**
     * 获取模块的所有限流器名称
     *
     * @param moduleName 模块名称
     * @return 限流器名称数组
     */
    public String[] getModuleRateLimiterNames(String moduleName) {
        String prefix = properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR;
        return rateLimiterInstances.keySet().stream()
                .filter(name -> name.startsWith(prefix))
                .toArray(String[]::new);
    }

    /**
     * 构建限流器名称
     */
    private String buildRateLimiterName(String moduleName, String purpose) {
        return properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR + purpose;
    }

    /**
     * 创建限流器实例
     */
    private RateLimiter createRateLimiter(String moduleName, String purpose, String name) {
        ModuleIsolationProperties.RateLimiterIsolation config = properties.getRateLimiter();

        RateLimiterConfig limiterConfig = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))  // 每秒刷新
                .limitForPeriod((int) config.getDefaultRate())  // 每秒请求数
                .timeoutDuration(Duration.ofMillis(config.getDefaultTimeoutMs()))  // 超时时间
                .build();

        return RateLimiter.of(name, limiterConfig);
    }

    /**
     * 限流器状态信息类
     */
    public static class RateLimiterState {
        private final String name;
        private final boolean active;
        private final double rate;
        private final long refreshPeriodSeconds;

        public RateLimiterState(String name, boolean active, double rate, long refreshPeriodSeconds) {
            this.name = name;
            this.active = active;
            this.rate = rate;
            this.refreshPeriodSeconds = refreshPeriodSeconds;
        }

        public String getName() { return name; }
        public boolean isActive() { return active; }
        public double getRate() { return rate; }
        public long getRefreshPeriodSeconds() { return refreshPeriodSeconds; }

        @Override
        public String toString() {
            return String.format("RateLimiter[%s]: active=%s, rate=%.1f/s, refresh=%ds",
                    name, active, rate, refreshPeriodSeconds);
        }
    }
}