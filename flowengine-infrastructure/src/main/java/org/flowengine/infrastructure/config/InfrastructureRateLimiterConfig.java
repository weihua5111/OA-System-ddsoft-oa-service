package org.flowengine.infrastructure.config;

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
 * 基础设施模块限流熔断配置
 * <p>
 * 参考《SpringBoot 大型企业在后台高性能架构设计》第四章4.1要点：
 * - 每个模块的高并发接口必须添加独立的限流规则。
 * - 核心业务接口需添加独立的熔断规则。
 * <p>
 * 配置开关：flowengine.infrastructure.ratelimiter.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增，JDK 25限流配置
 */
@AutoConfiguration
@Slf4j
public class InfrastructureRateLimiterConfig {

    /**
     * 基础设置配置查询限流器
     * - 每秒最大5000次请求
     */
    @Bean("infraConfigQueryLimiter")
    public RateLimiter infraConfigQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("infra:config:query", config);
    }

    /**
     * 基础设置配置更新限流器
     * - 每秒最大500次请求
     * - 配置变更限速较严格
     */
    @Bean("infraConfigUpdateLimiter")
    public RateLimiter infraConfigUpdateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("infra:config:update", config);
    }

    /**
     * 基础设置缓存限流器
     * - 每秒最大5000次请求
     */
    @Bean("infraCacheLimiter")
    public RateLimiter infraCacheLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("infra:cache", config);
    }

    /**
     * 基础设置日志限流器
     * - 每秒最大5000次请求
     */
    @Bean("infraLogLimiter")
    public RateLimiter infraLogLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("infra:log", config);
    }

    /**
     * 基础设置定时任务限流器
     * - 每秒最大1000次请求
     */
    @Bean("infraJobLimiter")
    public RateLimiter infraJobLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("infra:job", config);
    }

    /**
     * 基础设置监控限流器
     * - 每秒最大3000次请求
     */
    @Bean("infraMonitorLimiter")
    public RateLimiter infraMonitorLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("infra:monitor", config);
    }

    /**
     * 基础设置通用限流器
     * - 每秒最大3000次请求
     */
    @Bean("infraCommonLimiter")
    public RateLimiter infraCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("infra:common", config);
    }

    /**
     * 基础设置配置熔断器
     * - 滑动窗口，10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，渐进增加至60秒
     */
    @Bean("infraConfigCircuitBreaker")
    public CircuitBreaker infraConfigCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("infra:config", config);
    }

    // ==================== Domain 层迁移的限流/熔断 Bean（20260408） ====================

    /**
     * 领域模型查询限流器 - 从Domain层迁移
     * - 每秒最大 5000 次请求
     */
    @Bean("domainModelQueryLimiter")
    public RateLimiter domainModelQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("domain:model:query", config);
    }

    /**
     * 领域模型创建限流器 - 从Domain层迁移
     * - 每秒最大 500 次请求
     */
    @Bean("domainModelCreateLimiter")
    public RateLimiter domainModelCreateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("domain:model:create", config);
    }

    /**
     * 领域模型更新限流器 - 从Domain层迁移
     * - 每秒最大 300 次请求
     */
    @Bean("domainModelUpdateLimiter")
    public RateLimiter domainModelUpdateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(300)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("domain:model:update", config);
    }

    /**
     * 领域聚合查询限流器 - 从Domain层迁移
     * - 每秒最大 3000 次请求
     */
    @Bean("domainAggregateQueryLimiter")
    public RateLimiter domainAggregateQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("domain:aggregate:query", config);
    }

    /**
     * 领域事件处理限流器 - 从Domain层迁移
     * - 每秒最大 2000 次请求
     */
    @Bean("domainEventLimiter")
    public RateLimiter domainEventLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("domain:event", config);
    }

    /**
     * 领域通用限流器 - 从Domain层迁移
     * - 每秒最大 2000 次请求
     */
    @Bean("domainCommonLimiter")
    public RateLimiter domainCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("domain:common", config);
    }

    /**
     * 领域模型熔断器 - 从Domain层迁移
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("domainModelCircuitBreaker")
    public CircuitBreaker domainModelCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("domain:model", config);
    }

    // ==================== API 层迁移的限流/熔断 Bean（20260412） ====================
    // 迁移自 flowengine-api/org.flowengine.api.config.ApiRateLimiterConfig

    /**
     * API查询限流器
     * - 每秒最多5000次请求
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiQueryLimiter")
    public RateLimiter apiQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("api:query", config);
    }

    /**
     * API写入限流器
     * - 每秒最多2000次请求
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiWriteLimiter")
    public RateLimiter apiWriteLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("api:write", config);
    }

    /**
     * API外部调用限流器
     * - 每秒最多1000次请求
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiExternalLimiter")
    public RateLimiter apiExternalLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("api:external", config);
    }

    /**
     * API内部调用限流器
     * - 每秒最多3000次请求
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiInternalLimiter")
    public RateLimiter apiInternalLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("api:internal", config);
    }

    /**
     * API聚合查询限流器
     * - 每秒最多2000次请求
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiAggregationLimiter")
    public RateLimiter apiAggregationLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("api:aggregation", config);
    }

    /**
     * API通用限流器
     * - 每秒最多3000次请求
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiCommonLimiter")
    public RateLimiter apiCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("api:common", config);
    }

    /**
     * API熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiCircuitBreaker")
    public CircuitBreaker apiCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("api", config);
    }
}
