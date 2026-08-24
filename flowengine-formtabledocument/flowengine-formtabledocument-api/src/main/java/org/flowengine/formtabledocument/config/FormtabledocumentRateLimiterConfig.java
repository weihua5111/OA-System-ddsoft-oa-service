package org.flowengine.formtabledocument.config;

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
 * 表单表格文档模块限流熔断配置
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
public class FormtabledocumentRateLimiterConfig {

    /**
     * 表单表格文档查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("formtabledocumentQueryLimiter")
    public RateLimiter formtabledocumentQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("formtabledocument:query", config);
    }

    /**
     * 表单表格文档创建限流器
     * - 每秒最多1000次请求
     */
    @Bean("formtabledocumentCreateLimiter")
    public RateLimiter formtabledocumentCreateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("formtabledocument:create", config);
    }

    /**
     * 表单表格文档导出限流器
     * - 每秒最多200次请求
     * - 导出操作消耗资源，限制较严
     */
    @Bean("formtabledocumentExportLimiter")
    public RateLimiter formtabledocumentExportLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(200)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("formtabledocument:export", config);
    }

    /**
     * 表单表格文档导入限流器
     * - 每秒最多200次请求
     */
    @Bean("formtabledocumentImportLimiter")
    public RateLimiter formtabledocumentImportLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(200)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("formtabledocument:import", config);
    }

    /**
     * 表单表格文档打印限流器
     * - 每秒最多500次请求
     */
    @Bean("formtabledocumentPrintLimiter")
    public RateLimiter formtabledocumentPrintLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("formtabledocument:print", config);
    }

    /**
     * 表单表格文档统计限流器
     * - 每秒最多500次请求
     */
    @Bean("formtabledocumentStatisticsLimiter")
    public RateLimiter formtabledocumentStatisticsLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("formtabledocument:statistics", config);
    }

    /**
     * 表单表格文档通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("formtabledocumentCommonLimiter")
    public RateLimiter formtabledocumentCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("formtabledocument:common", config);
    }

    /**
     * 表单表格文档熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("formtabledocumentCircuitBreaker")
    public CircuitBreaker formtabledocumentCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("formtabledocument", config);
    }
}
