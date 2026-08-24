package org.flowengine.common.isolation.circuitbreaker;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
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
 * FlowEngine 模块熔断器管理器
 * <p>
 * 为每个业务模块提供独立的熔断器隔离，确保：
 * <ul>
 *   <li>不同模块的熔断器独立，互不干扰</li>
 *   <li>支持熔断器状态自动切换（CLOSED、OPEN、HALF_OPEN）</li>
 *   <li>支持配置失败率阈值、慢调用阈值、等待时间等</li>
 *   <li>支持模块级熔断器开关</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.isolation.circuit-breaker.enabled（默认true）
 * <p>
 * 使用方式：
 * <pre>
 * // 在业务代码中注入并使用
 * @Autowired
 * private ModuleCircuitBreakerManager circuitBreakerManager;
 *
 * // 为特定模块获取熔断器
 * CircuitBreaker circuitBreaker = circuitBreakerManager.getCircuitBreaker("workflow", "task");
 *
 * // 使用熔断器保护方法
 * Supplier<String> guardedSupplier = CircuitBreaker.decorateSupplier(circuitBreaker, () -> {
 *     // 业务逻辑
 * });
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.isolation.circuit-breaker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleCircuitBreakerManager {

    private static final Logger log = LoggerFactory.getLogger(ModuleCircuitBreakerManager.class);

    private static final String NAMESPACE_SEPARATOR = ":";

    private final ModuleIsolationProperties properties;
    private final Map<String, CircuitBreaker> circuitBreakerInstances = new ConcurrentHashMap<>();

    @Autowired
    public ModuleCircuitBreakerManager(ModuleIsolationProperties properties) {
        this.properties = properties;
        log.info("【ModuleCircuitBreakerManager】模块熔断器管理器初始化完成");
    }

    /**
     * 获取指定模块和用途的熔断器
     *
     * @param moduleName 模块名称（如 "im", "workflow", "notice"）
     * @param purpose 用途标识（如 "api", "task", "batch"）
     * @return 隔离后的熔断器
     */
    public CircuitBreaker getCircuitBreaker(String moduleName, String purpose) {
        String breakerName = buildBreakerName(moduleName, purpose);

        return circuitBreakerInstances.computeIfAbsent(breakerName, name -> {
            log.info("【ModuleCircuitBreakerManager】创建模块熔断器: module={}, purpose={}, name={}",
                    moduleName, purpose, name);
            return createCircuitBreaker(moduleName, purpose, name);
        });
    }

    /**
     * 获取指定模块的默认熔断器
     *
     * @param moduleName 模块名称
     * @return 隔离后的熔断器
     */
    public CircuitBreaker getModuleCircuitBreaker(String moduleName) {
        return getCircuitBreaker(moduleName, "default");
    }

    /**
     * 重置指定模块的所有熔断器
     *
     * @param moduleName 模块名称
     */
    public void resetModuleCircuitBreakers(String moduleName) {
        String prefix = properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR;
        circuitBreakerInstances.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .forEach(entry -> {
                    log.info("【ModuleCircuitBreakerManager】重置熔断器: {}", entry.getKey());
                    entry.getValue().reset();
                });
    }

    /**
     * 获取当前注册的熔断器数量
     *
     * @return 熔断器数量
     */
    public int getCircuitBreakerCount() {
        return circuitBreakerInstances.size();
    }

    /**
     * 构建熔断器名称
     */
    private String buildBreakerName(String moduleName, String purpose) {
        return properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName + NAMESPACE_SEPARATOR + purpose;
    }

    /**
     * 创建熔断器实例
     */
    private CircuitBreaker createCircuitBreaker(String moduleName, String purpose, String name) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(50)  // 失败率阈值 50%
                .slowCallRateThreshold(80)  // 慢调用率阈值 80%
                .slowCallDurationThreshold(Duration.ofSeconds(2))  // 慢调用阈值 2 秒
                .waitDurationInOpenState(Duration.ofSeconds(30))  // OPEN 状态等待 30 秒
                .permittedNumberOfCallsInHalfOpenState(3)  // HALF_OPEN 状态允许 3 次调用
                .minimumNumberOfCalls(10)  // 最小调用数 10 次
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)  // 基于计数的滑动窗口
                .slidingWindowSize(10)  // 滑动窗口大小 10
                .build();

        return CircuitBreaker.of(name, config);
    }
}