package org.flowengine.application.cqrs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * CQRS 配置属性
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Data
@ConfigurationProperties(prefix = "flowengine.cqrs")
public class CqrsProperties {

    /** 是否启用 CQRS 调度器 */
    private boolean enabled = true;

    /** 是否启用审计日志 */
    private boolean auditEnabled = true;

    /** 是否启用拦截器链 */
    private boolean interceptorEnabled = true;

    /** 是否启用指标收集 */
    private boolean metricsEnabled = true;

    /** 是否启用熔断器 */
    private boolean circuitBreakerEnabled = false;

    /** 是否启用限流 */
    private boolean rateLimiterEnabled = false;

    /** 是否启用事务（自动为命令加 @Transactional） */
    private boolean transactionEnabled = true;

    /** 是否启用异步支持 */
    private boolean asyncEnabled = true;

    /** 重试策略 */
    private RetryPolicy retry = new RetryPolicy();

    /** 超时配置 */
    private TimeoutConfig timeout = new TimeoutConfig();

    /** 审计配置 */
    private AuditConfig audit = new AuditConfig();

    /** 限流配置 */
    private RateLimitConfig rateLimit = new RateLimitConfig();

    /** 熔断配置 */
    private CircuitBreakerConfig circuitBreaker = new CircuitBreakerConfig();

    /**
     * 重试策略
     */
    @Data
    public static class RetryPolicy {
        /** 是否启用 */
        private boolean enabled = false;
        /** 最大尝试次数 */
        private int maxAttempts = 3;
        /** 初始退避（毫秒） */
        private long initialBackoffMs = 100L;
        /** 最大退避（毫秒） */
        private long maxBackoffMs = 5000L;
    }

    /**
     * 超时配置
     */
    @Data
    public static class TimeoutConfig {
        /** 命令执行超时（毫秒） */
        private long commandTimeoutMs = 30000L;
        /** 查询执行超时（毫秒） */
        private long queryTimeoutMs = 10000L;
    }

    /**
     * 审计配置
     */
    @Data
    public static class AuditConfig {
        /** 是否启用 */
        private boolean enabled = true;
        /** 是否打印 INFO 日志 */
        private boolean logOnSuccess = true;
        /** 是否打印 WARN 日志（失败时） */
        private boolean logOnFailure = true;
    }

    /**
     * 限流配置
     */
    @Data
    public static class RateLimitConfig {
        /** 每秒许可数 */
        private double permitsPerSecond = 1000.0;
        /** 单次突发许可数 */
        private int burstCapacity = 2000;
    }

    /**
     * 熔断配置
     */
    @Data
    public static class CircuitBreakerConfig {
        /** 失败率阈值（0-1） */
        private double failureRateThreshold = 0.5;
        /** 滑动窗口大小（调用次数） */
        private int slidingWindowSize = 100;
        /** 熔断持续时间（毫秒） */
        private long openDurationMs = 10000L;
        /** 半开尝试调用数 */
        private int permittedCallsInHalfOpen = 10;
    }
}
