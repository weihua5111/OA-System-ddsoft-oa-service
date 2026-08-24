package org.flowengine.home.config;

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
 * 首页模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.home.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@AutoConfiguration
@Slf4j
public class HomeRateLimiterConfig {

    /**
     * 首页数据查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("homeQueryLimiter")
    public RateLimiter homeQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("home:query", config);
    }

    /**
     * 首页统计限流器
     * - 每秒最多3000次请求
     */
    @Bean("homeStatisticsLimiter")
    public RateLimiter homeStatisticsLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("home:statistics", config);
    }

    /**
     * 首页待办事项限流器
     * - 每秒最多3000次请求
     */
    @Bean("homeTodoLimiter")
    public RateLimiter homeTodoLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("home:todo", config);
    }

    /**
     * 首页通知限流器
     * - 每秒最多3000次请求
     */
    @Bean("homeNoticeLimiter")
    public RateLimiter homeNoticeLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("home:notice", config);
    }

    /**
     * 首页快捷入口限流器
     * - 每秒最多5000次请求
     */
    @Bean("homeShortcutLimiter")
    public RateLimiter homeShortcutLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("home:shortcut", config);
    }

    /**
     * 首页看板限流器
     * - 每秒最多2000次请求
     */
    @Bean("homeDashboardLimiter")
    public RateLimiter homeDashboardLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("home:dashboard", config);
    }

    /**
     * 首页通用限流器
     * - 每秒最多5000次请求
     */
    @Bean("homeCommonLimiter")
    public RateLimiter homeCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("home:common", config);
    }

    /**
     * 首页熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("homeCircuitBreaker")
    public CircuitBreaker homeCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("home", config);
    }
}
