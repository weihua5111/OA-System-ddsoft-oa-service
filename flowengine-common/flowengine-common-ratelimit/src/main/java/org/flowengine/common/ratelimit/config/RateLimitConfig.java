package org.flowengine.common.ratelimit.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.ratelimit.RateLimitConstants;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * 分级限流配置
 * <p>
 * 提供5个级别的限流器，优先级从高到低：
 * <ul>
 *   <li>P0: 200/s - 极高优先级，核心交易（支付、下单、充值）</li>
 *   <li>P1: 100/s - 高优先级，用户操作（评论、点赞、发帖）</li>
 *   <li>P2: 50/s  - 普通优先级，查询操作（列表、详情）</li>
 *   <li>P3: 20/s  - 低优先级，统计报表（报表生成、数据导出）</li>
 *   <li>P4: 10/s  - 极低优先级，后台任务（日志处理、缓存刷新）</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.common.ratelimit.enabled（默认true）
 * 
 * @author 陈伟华
 * @since 2026-04-03
 */
@AutoConfiguration
@Slf4j
public class RateLimitConfig {
    
    /**
     * P0 极高优先级限流器
     * <p>限制：200次/秒，超时500ms
     */
    @Bean
    public RateLimiter p0RateLimiter(RateLimiterRegistry registry) {
        log.info("初始化 P0 限流器: {}次/秒", RateLimitConstants.P0_REQUESTS_PER_SECOND);
        return registry.rateLimiter(
            RateLimitConstants.RATE_LIMITER_P0,
            RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(RateLimitConstants.P0_REQUESTS_PER_SECOND)
                .timeoutDuration(Duration.ofMillis(RateLimitConstants.DEFAULT_TIMEOUT_MS))
                .build()
        );
    }
    
    /**
     * P1 高优先级限流器
     * <p>限制：100次/秒，超时500ms
     */
    @Bean
    public RateLimiter p1RateLimiter(RateLimiterRegistry registry) {
        log.info("初始化 P1 限流器: {}次/秒", RateLimitConstants.P1_REQUESTS_PER_SECOND);
        return registry.rateLimiter(
            RateLimitConstants.RATE_LIMITER_P1,
            RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(RateLimitConstants.P1_REQUESTS_PER_SECOND)
                .timeoutDuration(Duration.ofMillis(RateLimitConstants.DEFAULT_TIMEOUT_MS))
                .build()
        );
    }
    
    /**
     * P2 普通优先级限流器
     * <p>限制：50次/秒，超时500ms
     */
    @Bean
    public RateLimiter p2RateLimiter(RateLimiterRegistry registry) {
        log.info("初始化 P2 限流器: {}次/秒", RateLimitConstants.P2_REQUESTS_PER_SECOND);
        return registry.rateLimiter(
            RateLimitConstants.RATE_LIMITER_P2,
            RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(RateLimitConstants.P2_REQUESTS_PER_SECOND)
                .timeoutDuration(Duration.ofMillis(RateLimitConstants.DEFAULT_TIMEOUT_MS))
                .build()
        );
    }
    
    /**
     * P3 低优先级限流器
     * <p>限制：20次/秒，超时500ms
     */
    @Bean
    public RateLimiter p3RateLimiter(RateLimiterRegistry registry) {
        log.info("初始化 P3 限流器: {}次/秒", RateLimitConstants.P3_REQUESTS_PER_SECOND);
        return registry.rateLimiter(
            RateLimitConstants.RATE_LIMITER_P3,
            RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(RateLimitConstants.P3_REQUESTS_PER_SECOND)
                .timeoutDuration(Duration.ofMillis(RateLimitConstants.DEFAULT_TIMEOUT_MS))
                .build()
        );
    }
    
    /**
     * P4 极低优先级限流器
     * <p>限制：10次/秒，超时500ms
     */
    @Bean
    public RateLimiter p4RateLimiter(RateLimiterRegistry registry) {
        log.info("初始化 P4 限流器: {}次/秒", RateLimitConstants.P4_REQUESTS_PER_SECOND);
        return registry.rateLimiter(
            RateLimitConstants.RATE_LIMITER_P4,
            RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(RateLimitConstants.P4_REQUESTS_PER_SECOND)
                .timeoutDuration(Duration.ofMillis(RateLimitConstants.DEFAULT_TIMEOUT_MS))
                .build()
        );
    }
}
