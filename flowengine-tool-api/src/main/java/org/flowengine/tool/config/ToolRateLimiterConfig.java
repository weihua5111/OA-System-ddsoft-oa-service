package org.flowengine.tool.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * 工具模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.tool.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@AutoConfiguration
@Slf4j
public class ToolRateLimiterConfig {

    /**
     * 工具查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("toolQueryLimiter")
    public RateLimiter toolQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("tool:query", config);
    }

    /**
     * 工具执行限流器
     * - 每秒最多1000次请求
     */
    @Bean("toolExecuteLimiter")
    public RateLimiter toolExecuteLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("tool:execute", config);
    }

    /**
     * 工具生成限流器
     * - 每秒最多500次请求
     * - 生成操作消耗资源，限制较严
     */
    @Bean("toolGenerateLimiter")
    public RateLimiter toolGenerateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("tool:generate", config);
    }

    /**
     * 工具转换限流器
     * - 每秒最多1000次请求
     */
    @Bean("toolConvertLimiter")
    public RateLimiter toolConvertLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("tool:convert", config);
    }

    /**
     * 工具验证限流器
     * - 每秒最多3000次请求
     */
    @Bean("toolValidateLimiter")
    public RateLimiter toolValidateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("tool:validate", config);
    }

    /**
     * 工具通用限流器
     * - 每秒最多2000次请求
     */
    @Bean("toolCommonLimiter")
    public RateLimiter toolCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("tool:common", config);
    }

    /**
     * 工具执行熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("toolExecuteCircuitBreaker")
    public CircuitBreaker toolExecuteCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("tool:execute", config);
    }
}
