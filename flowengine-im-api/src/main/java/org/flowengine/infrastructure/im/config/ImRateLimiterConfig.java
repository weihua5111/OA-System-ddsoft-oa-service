package org.flowengine.infrastructure.im.config;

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
 * IM模块限流与熔断器配置
 * <p>
 * 使用 Resilience4j 实现限流和熔断，支持以下功能：
 * - 限流器保护接口不被过度调用
 * - 熔断器防止级联故障
 * - 基于滑动窗口的流量控制
 *
 * @author 陈伟华
 * @note 20260402-新增，JDK 25限流熔断配置
 */
@Slf4j
@Configuration
public class ImRateLimiterConfig {

    /**
     * IM消息发送限流器
     * - 每秒最多5000次请求
     * - 超过限制等待200ms
     */
    @Bean("imMessageSendLimiter")
    public RateLimiter imMessageSendLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("im:message:send", config);
    }

    /**
     * IM消息查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("imMessageQueryLimiter")
    public RateLimiter imMessageQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("im:message:query", config);
    }

    /**
     * IM会话操作限流器
     * - 每秒最多3000次请求
     */
    @Bean("imConversationLimiter")
    public RateLimiter imConversationLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("im:conversation", config);
    }

    /**
     * IM联系人操作限流器
     * - 每秒最多3000次请求
     */
    @Bean("imContactLimiter")
    public RateLimiter imContactLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("im:contact", config);
    }

    /**
     * IM群组操作限流器
     * - 每秒最多2000次请求
     */
    @Bean("imGroupLimiter")
    public RateLimiter imGroupLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("im:group", config);
    }

    /**
     * IM文件传输限流器
     * - 每秒最多1000次请求
     * - 文件上传下载限制较严格
     */
    @Bean("imFileLimiter")
    public RateLimiter imFileLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("im:file", config);
    }

    /**
     * IM通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("imCommonLimiter")
    public RateLimiter imCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("im:common", config);
    }

    /**
     * IM消息发送熔断器
     * - 滑动窗口：10次调用
     * - 最小调用数：5次
     * - 失败率阈值：50%
     * - 熔断持续时间：10秒
     * - 半开状态允许3次调用
     */
    @Bean("imMessageCircuitBreaker")
    public CircuitBreaker imMessageCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("im:message", config);
    }
}
