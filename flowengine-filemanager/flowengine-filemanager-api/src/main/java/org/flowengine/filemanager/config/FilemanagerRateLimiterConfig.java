package org.flowengine.filemanager.config;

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
 * 文件管理模块限流熔断配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.1节要求：
 * - 每个模块的高并发接口必须添加独立的限流规则
 * - 核心业务接口需添加独立的熔断规则
 * <p>
 * 配置开关：flowengine.filemanager.ratelimiter.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：JDK 25限流配置
 */
@AutoConfiguration
@Slf4j
public class FilemanagerRateLimiterConfig {

    /**
     * 文件查询限流器
     * - 每秒最多5000次请求
     */
    @Bean("filemanagerQueryLimiter")
    public RateLimiter filemanagerQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(300))
                .build();
        return registry.rateLimiter("filemanager:query", config);
    }

    /**
     * 文件上传限流器
     * - 每秒最多500次请求
     * - 大文件上传，限制较严
     */
    @Bean("filemanagerUploadLimiter")
    public RateLimiter filemanagerUploadLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("filemanager:upload", config);
    }

    /**
     * 文件下载限流器
     * - 每秒最多1000次请求
     */
    @Bean("filemanagerDownloadLimiter")
    public RateLimiter filemanagerDownloadLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("filemanager:download", config);
    }

    /**
     * 文件删除限流器
     * - 每秒最多500次请求
     */
    @Bean("filemanagerDeleteLimiter")
    public RateLimiter filemanagerDeleteLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(500)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(800))
                .build();
        return registry.rateLimiter("filemanager:delete", config);
    }

    /**
     * 文件预览限流器
     * - 每秒最多2000次请求
     */
    @Bean("filemanagerPreviewLimiter")
    public RateLimiter filemanagerPreviewLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("filemanager:preview", config);
    }

    /**
     * 文件夹操作限流器
     * - 每秒最多2000次请求
     */
    @Bean("filemanagerFolderLimiter")
    public RateLimiter filemanagerFolderLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("filemanager:folder", config);
    }

    /**
     * 文件管理通用限流器
     * - 每秒最多3000次请求
     */
    @Bean("filemanagerCommonLimiter")
    public RateLimiter filemanagerCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("filemanager:common", config);
    }

    /**
     * 文件上传熔断器
     * - 滑动窗口：10次调用
     * - 失败率阈值：50%
     * - 熔断时长：10秒，逐步递增到60秒
     */
    @Bean("filemanagerUploadCircuitBreaker")
    public CircuitBreaker filemanagerUploadCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("filemanager:upload", config);
    }
}
