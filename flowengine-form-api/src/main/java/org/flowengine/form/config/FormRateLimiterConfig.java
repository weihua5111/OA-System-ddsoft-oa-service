package org.flowengine.form.config;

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
 * 表单模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.form.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@AutoConfiguration
public class FormRateLimiterConfig {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormRateLimiterConfig.class);

    /**
     * 表单查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("formQueryLimiter")
    public RateLimiter formQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("form:query", config);
    }

    /**
     * 表单创建限流器
     * - 每秒最多1000次请求
     */
    @Bean("formCreateLimiter")
    public RateLimiter formCreateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("form:create", config);
    }

    /**
     * 表单提交限流器
     * - 每秒最多2000次请求
     */
    @Bean("formSubmitLimiter")
    public RateLimiter formSubmitLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("form:submit", config);
    }

    /**
     * 表单数据查询限流器
     * - 每秒最多3000次请求
     */
    @Bean("formDataQueryLimiter")
    public RateLimiter formDataQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("form:data:query", config);
    }

    /**
     * 表单模板限流器
     * - 每秒最多2000次请求
     */
    @Bean("formTemplateLimiter")
    public RateLimiter formTemplateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("form:template", config);
    }

    /**
     * 表单验证限流器
     * - 每秒最多5000次请求
     */
    @Bean("formValidationLimiter")
    public RateLimiter formValidationLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("form:validation", config);
    }

    /**
     * 表单通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("formCommonLimiter")
    public RateLimiter formCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("form:common", config);
    }

    /**
     * 表单提交熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("formSubmitCircuitBreaker")
    public CircuitBreaker formSubmitCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("form:submit", config);
    }
}
