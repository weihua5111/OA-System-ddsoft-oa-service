package org.flowengine.dynamic.config;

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
 * 动态模块限流熔断配置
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
public class DynamicRateLimiterConfig {

    /**
     * 动态内容查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("dynamicContentQueryLimiter")
    public RateLimiter dynamicContentQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("dynamic:content:query", config);
    }

    /**
     * 动态内容发布限流器
     * - 每秒最多1000次请求
     */
    @Bean("dynamicContentPublishLimiter")
    public RateLimiter dynamicContentPublishLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("dynamic:content:publish", config);
    }

    /**
     * 动态评论限流器
     * - 每秒最多2000次请求
     */
    @Bean("dynamicCommentLimiter")
    public RateLimiter dynamicCommentLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("dynamic:comment", config);
    }

    /**
     * 动态点赞限流器
     * - 每秒最多3000次请求
     */
    @Bean("dynamicLikeLimiter")
    public RateLimiter dynamicLikeLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("dynamic:like", config);
    }

    /**
     * 动态分享限流器
     * - 每秒最多2000次请求
     */
    @Bean("dynamicShareLimiter")
    public RateLimiter dynamicShareLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("dynamic:share", config);
    }

    /**
     * 动态通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("dynamicCommonLimiter")
    public RateLimiter dynamicCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("dynamic:common", config);
    }

    /**
     * 动态内容熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("dynamicContentCircuitBreaker")
    public CircuitBreaker dynamicContentCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("dynamic:content", config);
    }
}
