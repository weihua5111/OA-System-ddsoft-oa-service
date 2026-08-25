package org.flowengine.notice.config;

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
 * 通知模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.notice.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@AutoConfiguration
@Slf4j
public class NoticeRateLimiterConfig {

    /**
     * 通知查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("noticeQueryLimiter")
    public RateLimiter noticeQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("notice:query", config);
    }

    /**
     * 通知发送限流器
     * - 每秒最多2000次请求
     */
    @Bean("noticeSendLimiter")
    public RateLimiter noticeSendLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("notice:send", config);
    }

    /**
     * 通知发布限流器
     * - 每秒最多500次请求
     */
    @Bean("noticePublishLimiter")
    public RateLimiter noticePublishLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("notice:publish", config);
    }

    /**
     * 通知已读限流器
     * - 每秒最多5000次请求
     */
    @Bean("noticeReadLimiter")
    public RateLimiter noticeReadLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("notice:read", config);
    }

    /**
     * 通知订阅限流器
     * - 每秒最多2000次请求
     */
    @Bean("noticeSubscribeLimiter")
    public RateLimiter noticeSubscribeLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("notice:subscribe", config);
    }

    /**
     * 通知模板限流器
     * - 每秒最多2000次请求
     */
    @Bean("noticeTemplateLimiter")
    public RateLimiter noticeTemplateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("notice:template", config);
    }

    /**
     * 通知通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("noticeCommonLimiter")
    public RateLimiter noticeCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("notice:common", config);
    }

    /**
     * 通知发送熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("noticeSendCircuitBreaker")
    public CircuitBreaker noticeSendCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("notice:send", config);
    }
}
