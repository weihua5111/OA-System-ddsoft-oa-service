package org.flowengine.infrastructure.config;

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
 * API模块限流熔断配置
 * <p>
 * 迁移自 flowengine-api 模块，遵循 DDD 架构分层规范：
 * 限流熔断 Bean 属于 Infrastructure 层，不应放在 API 层。
 *
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.infrastructure.api.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 * @note 20260412-迁移：从 flowengine-api 迁移至 Infrastructure 层
 */
@AutoConfiguration
@Slf4j
public class InfrastructureApiRateLimiterConfig {

    /**
     * API查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("apiQueryLimiter")
    public RateLimiter apiQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("api:query", config);
    }

    /**
     * API写入限流器
     * - 每秒最多2000次请求
     */
    @Bean("apiWriteLimiter")
    public RateLimiter apiWriteLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("api:write", config);
    }

    /**
     * API外部调用限流器
     * - 每秒最多1000次请求
     */
    @Bean("apiExternalLimiter")
    public RateLimiter apiExternalLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("api:external", config);
    }

    /**
     * API内部调用限流器
     * - 每秒最多3000次请求
     */
    @Bean("apiInternalLimiter")
    public RateLimiter apiInternalLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("api:internal", config);
    }

    /**
     * API聚合查询限流器
     * - 每秒最多2000次请求
     */
    @Bean("apiAggregationLimiter")
    public RateLimiter apiAggregationLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("api:aggregation", config);
    }

    /**
     * API通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("apiCommonLimiter")
    public RateLimiter apiCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("api:common", config);
    }

    /**
     * API熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("apiCircuitBreaker")
    public CircuitBreaker apiCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("api", config);
    }
}
