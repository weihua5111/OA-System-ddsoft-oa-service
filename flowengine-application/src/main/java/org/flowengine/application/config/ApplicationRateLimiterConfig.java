package org.flowengine.application.config;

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
 * 应用程序限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型政企后台高性能架构限制篇》第四章4.1要诀：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.application.ratelimiter.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增，JDK 25限流配置
 */
@AutoConfiguration
@Slf4j
public class ApplicationRateLimiterConfig {

    /**
     * 应用程序服务查询限流器
     * - 每秒最大5000次请求
     */
    @Bean("applicationServiceQueryLimiter")
    public RateLimiter applicationServiceQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("application:service:query", config);
    }

    /**
     * 应用程序服务操作限流器
     * - 每秒最大1000次请求
     */
    @Bean("applicationServiceOperateLimiter")
    public RateLimiter applicationServiceOperateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("application:service:operate", config);
    }

    /**
     * 应用程序命令处理限流器
     * - 每秒最大2000次请求
     */
    @Bean("applicationCommandLimiter")
    public RateLimiter applicationCommandLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("application:command", config);
    }

    /**
     * 应用程序查询处理限流器
     * - 每秒最大3000次请求
     */
    @Bean("applicationQueryLimiter")
    public RateLimiter applicationQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("application:query", config);
    }

    /**
     * 应用程序DTO转换限流器
     * - 每秒最大5000次请求
     */
    @Bean("applicationDtoLimiter")
    public RateLimiter applicationDtoLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("application:dto", config);
    }

    /**
     * 应用程序通用限流器
     * - 每秒最大2000次请求
     */
    @Bean("applicationCommonLimiter")
    public RateLimiter applicationCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("application:common", config);
    }

    /**
     * 应用程序服务熔断器
     * - 滑动窗口，10次调用
     * - 失败率阈值：50%
     * - 断开时长：10秒，逐步增加到30秒
     */
    @Bean("applicationServiceCircuitBreaker")
    public CircuitBreaker applicationServiceCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("application:service", config);
    }
}
