package org.flowengine.common.ratelimit.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 全局限流熔断配置
 * <p>
 * 提供共享的 Registry Bean，避免多个模块重复定义导致冲突。
 * 各模块的限流器和熔断器应引用这些共享的 Registry。
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
public class GlobalRateLimiterConfig {

    @Bean
    public RateLimiterRegistry rateLimiterRegistry() {
        log.info("初始化全局 RateLimiterRegistry");
        return RateLimiterRegistry.ofDefaults();
    }

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        log.info("初始化全局 CircuitBreakerRegistry");
        return CircuitBreakerRegistry.ofDefaults();
    }
}
