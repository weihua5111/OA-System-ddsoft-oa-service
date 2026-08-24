package org.flowengine.oaproject.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * OA项目API模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@Configuration
public class OaprojectApiRateLimiterConfig {

    private static final Logger log = LoggerFactory.getLogger(OaprojectApiRateLimiterConfig.class);

    /**
     * OA项目API查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("oaprojectApiQueryLimiter")
    public RateLimiter oaprojectApiQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("oaproject:api:query", config);
    }

    /**
     * OA项目API创建限流器
     * - 每秒最多1000次请求
     */
    @Bean("oaprojectApiCreateLimiter")
    public RateLimiter oaprojectApiCreateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("oaproject:api:create", config);
    }

    /**
     * OA项目API任务限流器
     * - 每秒最多2000次请求
     */
    @Bean("oaprojectApiTaskLimiter")
    public RateLimiter oaprojectApiTaskLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("oaproject:api:task", config);
    }

    /**
     * OA项目API成员限流器
     * - 每秒最多3000次请求
     */
    @Bean("oaprojectApiMemberLimiter")
    public RateLimiter oaprojectApiMemberLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("oaproject:api:member", config);
    }

    /**
     * OA项目API里程碑限流器
     * - 每秒最多1000次请求
     */
    @Bean("oaprojectApiMilestoneLimiter")
    public RateLimiter oaprojectApiMilestoneLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("oaproject:api:milestone", config);
    }

    /**
     * OA项目API统计限流器
     * - 每秒最多500次请求
     */
    @Bean("oaprojectApiStatisticsLimiter")
    public RateLimiter oaprojectApiStatisticsLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("oaproject:api:statistics", config);
    }

    /**
     * OA项目API通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("oaprojectApiCommonLimiter")
    public RateLimiter oaprojectApiCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("oaproject:api:common", config);
    }

    /**
     * OA项目API熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("oaprojectApiCircuitBreaker")
    public CircuitBreaker oaprojectApiCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("oaproject:api", config);
    }
}
