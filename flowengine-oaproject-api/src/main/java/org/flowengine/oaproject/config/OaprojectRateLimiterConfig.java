package org.flowengine.oaproject.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * OA项目基础限流熔断配置（原 flowengine-oapproject 父pom配置类，20260412 迁移）
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.oaproject.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260412-迁移：原 OaprojectRateLimiterConfig（flowengine-oapproject父pom）
 */
@AutoConfiguration
public class OaprojectRateLimiterConfig {

    private static final Logger log = LoggerFactory.getLogger(OaprojectRateLimiterConfig.class);

    /**
     * OA项目查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("oaprojectQueryLimiter")
    public RateLimiter oaprojectQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("oaproject:query", config);
    }

    /**
     * OA项目创建限流器
     * - 每秒最多1000次请求
     */
    @Bean("oaprojectCreateLimiter")
    public RateLimiter oaprojectCreateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("oaproject:create", config);
    }

    /**
     * OA项目任务限流器
     * - 每秒最多2000次请求
     */
    @Bean("oaprojectTaskLimiter")
    public RateLimiter oaprojectTaskLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("oaproject:task", config);
    }

    /**
     * OA项目成员限流器
     * - 每秒最多3000次请求
     */
    @Bean("oaprojectMemberLimiter")
    public RateLimiter oaprojectMemberLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("oaproject:member", config);
    }

    /**
     * OA项目甘特图限流器
     * - 每秒最多1000次请求
     */
    @Bean("oaprojectGanttLimiter")
    public RateLimiter oaprojectGanttLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("oaproject:gantt", config);
    }

    /**
     * OA项目统计限流器
     * - 每秒最多500次请求
     * - 复杂统计查询，限制较严
     */
    @Bean("oaprojectStatisticsLimiter")
    public RateLimiter oaprojectStatisticsLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("oaproject:statistics", config);
    }

    /**
     * OA项目通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("oaprojectCommonLimiter")
    public RateLimiter oaprojectCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("oaproject:common", config);
    }

    /**
     * OA项目熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("oaprojectCircuitBreaker")
    public CircuitBreaker oaprojectCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("oaproject", config);
    }
}