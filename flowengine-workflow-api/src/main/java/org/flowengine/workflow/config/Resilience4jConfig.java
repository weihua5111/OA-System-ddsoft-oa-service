package org.flowengine.workflow.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j 限流熔断配置
 * <p>
 * 分级限流器：
 * - flowSubmitRateLimiter: 核准提交 100次/秒
 * - queryListRateLimiter: 列表查询 1000次/秒
 * - queryDetailRateLimiter: 详情查询 2000次/秒
 * - exportRateLimiter: 统计导出 10次/秒
 * <p>
 * 熔断器：failureRateThreshold=50%, slowCallRateThreshold=80%
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Configuration
public class Resilience4jConfig {

    /**
     * 高优先限流器-核准提交（每秒允许 100 次）
     * 用于流程提交、审核等核心写操作
     */
    @Bean
    public RateLimiter flowSubmitRateLimiter() {
        return RateLimiter.of("flowSubmitRateLimiter", RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(100)
                .timeoutDuration(Duration.ofMillis(50))
                .build());
    }

    /**
     * 普通优先限流器-列表查询（每秒允许 1000 次）
     * 用于流程列表、任务列表等查询操作
     */
    @Bean
    public RateLimiter queryListRateLimiter() {
        return RateLimiter.of("queryListRateLimiter", RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(1000)
                .timeoutDuration(Duration.ofMillis(100))
                .build());
    }

    /**
     * 普通优先限流器-详情查询（每秒允许 2000 次）
     * 用于流程详情、任务详情等高频率查询操作
     */
    @Bean
    public RateLimiter queryDetailRateLimiter() {
        return RateLimiter.of("queryDetailRateLimiter", RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(2000)
                .timeoutDuration(Duration.ofMillis(100))
                .build());
    }

    /**
     * 低优先限流器-统计导出（每秒允许 10 次）
     * 用于导出操作，限制资源消耗
     */
    @Bean
    public RateLimiter exportRateLimiter() {
        return RateLimiter.of("exportRateLimiter", RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(10)
                .timeoutDuration(Duration.ofMillis(200))
                .build());
    }

    /**
     * 工作流熔断器配置
     * <p>
     * - failureRateThreshold: 失败率阈值 50%
     * - slowCallRateThreshold: 慢调用率阈值 80%
     * - slowCallDurationThreshold: 慢调用阈值 2秒
     * - waitDurationInOpenState: 熔断开启后的等待时间 1分钟
     * - slidingWindowSize: 滑动窗口大小 100次调用
     * - minimumNumberOfCalls: 最小调用次数 20
     * - permittedNumberOfCallsInHalfOpenState: 半开状态允许的调用次数 10
     */
    @Bean
    public CircuitBreaker flowCircuitBreaker() {
        return CircuitBreaker.of("flowCircuitBreaker", CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .slowCallRateThreshold(80)
                .slowCallDurationThreshold(Duration.ofSeconds(2))
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .slidingWindowSize(100)
                .minimumNumberOfCalls(20)
                .permittedNumberOfCallsInHalfOpenState(10)
                .build());
    }

    /**
     * 工作流重试配置（指数退避：1s → 2s → 4s）
     * 用于临时故障的自动重试
     */
    @Bean
    public Retry flowRetry() {
        return Retry.of("flowRetry", RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(1000))
                .retryExceptions(
                        java.io.IOException.class,
                        java.util.concurrent.TimeoutException.class
                )
                .build());
    }
}
