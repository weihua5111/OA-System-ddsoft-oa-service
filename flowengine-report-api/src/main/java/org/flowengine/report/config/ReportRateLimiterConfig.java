package org.flowengine.report.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 报表模块限流配置
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Configuration
public class ReportRateLimiterConfig {

    /**
     * 报表查询限流器
     */
    @Bean
    public RateLimiter reportQueryRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(100)
                .timeoutDuration(Duration.ofSeconds(5))
                .build();
        return RateLimiter.of("reportQuery", config);
    }

    /**
     * 报表导出限流器
     */
    @Bean
    public RateLimiter reportExportRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofMinutes(1))
                .limitForPeriod(10)
                .timeoutDuration(Duration.ofSeconds(30))
                .build();
        return RateLimiter.of("reportExport", config);
    }

    /**
     * 报表设计器限流器
     */
    @Bean
    public RateLimiter reportDesignerRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(50)
                .timeoutDuration(Duration.ofSeconds(10))
                .build();
        return RateLimiter.of("reportDesigner", config);
    }
}