package org.flowengine.admin.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * 管理端限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型政企后台高性能架构限制篇》第四章4.1要诀：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.ratelimiter.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增，JDK 25限流配置
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.ratelimiter", name = "enabled", havingValue = "true", matchIfMissing = true)
@Slf4j
public class AdminRateLimiterConfig {

    /**
     * 管理员登录限流器
     * - 每秒最大200次请求
     * - 敏感操作，限制较严
     */
    @Bean("adminLoginLimiter")
    public RateLimiter adminLoginLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(200)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("admin:login", config);
    }

    /**
     * 管理员用户查询限流器
     * - 每秒最大3000次请求
     */
    @Bean("adminUserQueryLimiter")
    public RateLimiter adminUserQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("admin:user:query", config);
    }

    /**
     * 管理员用户操作限流器
     * - 每秒最大500次请求
     */
    @Bean("adminUserManageLimiter")
    public RateLimiter adminUserManageLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("admin:user:manage", config);
    }

    /**
     * 管理员角色查询限流器
     * - 每秒最大3000次请求
     */
    @Bean("adminRoleQueryLimiter")
    public RateLimiter adminRoleQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("admin:role:query", config);
    }

    /**
     * 管理员角色操作限流器
     * - 每秒最大300次请求
     */
    @Bean("adminRoleManageLimiter")
    public RateLimiter adminRoleManageLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(300)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("admin:role:manage", config);
    }

    /**
     * 管理员菜单查询限流器
     * - 每秒最大5000次请求
     */
    @Bean("adminMenuQueryLimiter")
    public RateLimiter adminMenuQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(200))
                .build();
        return registry.rateLimiter("admin:menu:query", config);
    }

    /**
     * 管理员菜单操作限流器
     * - 每秒最大200次请求
     */
    @Bean("adminMenuManageLimiter")
    public RateLimiter adminMenuManageLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(200)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("admin:menu:manage", config);
    }

    /**
     * 管理员部门查询限流器
     * - 每秒最大3000次请求
     */
    @Bean("adminDeptQueryLimiter")
    public RateLimiter adminDeptQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("admin:dept:query", config);
    }

    /**
     * 管理员部门操作限流器
     * - 每秒最大200次请求
     */
    @Bean("adminDeptManageLimiter")
    public RateLimiter adminDeptManageLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(200)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("admin:dept:manage", config);
    }

    /**
     * 管理员通用限流器
     * - 每秒最大2000次请求
     */
    @Bean("adminCommonLimiter")
    public RateLimiter adminCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("admin:common", config);
    }

    /**
     * 管理员用户熔断器
     * - 滑动窗口，10次调用
     * - 失败率阈值：50%
     * - 断开时长：10秒，逐步增加到30秒
     */
    @Bean("adminUserCircuitBreaker")
    public CircuitBreaker adminUserCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("admin:user", config);
    }

    /**
     * 管理员登录熔断器
     * - 滑动窗口，5次调用
     * - 失败率阈值：50%
     * - 断开时长：30秒
     */
    @Bean("adminLoginCircuitBreaker")
    public CircuitBreaker adminLoginCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(5)
                .minimumNumberOfCalls(3)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                .build();
        return registry.circuitBreaker("admin:login", config);
    }
}
