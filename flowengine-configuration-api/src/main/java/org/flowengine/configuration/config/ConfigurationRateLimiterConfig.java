package org.flowengine.configuration.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 系统配置模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@Slf4j
@Configuration
public class ConfigurationRateLimiterConfig {

    /**
     * 配置查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("configQueryLimiter")
    public RateLimiter configQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("configuration:query", config);
    }

    /**
     * 配置更新限流器
     * - 每秒最多200次请求
     * - 配置变更非常敏感，限制最严
     */
    @Bean("configUpdateLimiter")
    public RateLimiter configUpdateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(200)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("configuration:update", config);
    }

    /**
     * 配置字典查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("configDictQueryLimiter")
    public RateLimiter configDictQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("configuration:dict:query", config);
    }

    /**
     * 配置字典更新限流器
     * - 每秒最多300次请求
     */
    @Bean("configDictUpdateLimiter")
    public RateLimiter configDictUpdateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(300)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("configuration:dict:update", config);
    }

    /**
     * 配置参数限流器
     * - 每秒最多3000次请求
     */
    @Bean("configParamLimiter")
    public RateLimiter configParamLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("configuration:param", config);
    }

    /**
     * 配置通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("configCommonLimiter")
    public RateLimiter configCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("configuration:common", config);
    }

    /**
     * 配置更新熔断器
     * - 滑动窗口：5次调用
     * - 失败率阈值：50%
     * - 熔断时长：30秒
     */
    @Bean("configUpdateCircuitBreaker")
    public CircuitBreaker configUpdateCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(5)
                .minimumNumberOfCalls(3)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                .build();
        return registry.circuitBreaker("configuration:update", config);
    }
}
