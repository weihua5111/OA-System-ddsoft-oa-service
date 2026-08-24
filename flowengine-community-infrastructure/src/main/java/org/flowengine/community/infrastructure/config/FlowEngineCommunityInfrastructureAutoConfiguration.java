package org.flowengine.community.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * FlowEngine Community Infrastructure 自动配置类
 *
 * <p>将原本在 API 层的配置类统一收纳到 Infrastructure 层，
 * API 层通过 @Import(FlowEngineCommunityInfrastructureAutoConfiguration.class) 引入。
 * </p>
 *
 * <p>此配置文件专门收纳从 flowengine-community-api 迁移过来的配置类，
 * 包括：Redis、Caffeine、线程池、限流、熔断、虚拟线程、布隆过滤器等。
 * </p>
 *
 * @author 陈伟华
 * @since 2026-04-12 阶段二十三
 */
@Configuration
public class FlowEngineCommunityInfrastructureAutoConfiguration {

    // ==================== Redis 配置 ====================

    @Bean("communityRedisTemplate")
    public RedisTemplate<String, Object> communityRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(stringSerializer);
        template.setHashValueSerializer(stringSerializer);
        template.afterPropertiesSet();
        return template;
    }

    @Bean("communityStringRedisTemplate")
    public StringRedisTemplate communityStringRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        StringRedisTemplate template = new StringRedisTemplate();
        template.setConnectionFactory(factory);
        return template;
    }

    // ==================== 线程池配置 ====================

    @Bean("communityTaskExecutor")
    public ThreadPoolTaskExecutor communityTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(1000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("community-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Bean("communityAsyncExecutor")
    public ThreadPoolTaskExecutor communityAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(30);
        executor.setThreadNamePrefix("community-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    // ==================== 限流与熔断配置 ====================

    @Bean("communityArticleQueryLimiter")
    public RateLimiter communityArticleQueryLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(5000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("community:article:query", config);
    }

    @Bean("communityArticleCreateLimiter")
    public RateLimiter communityArticleCreateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(1000))
                .build();
        return registry.rateLimiter("community:article:create", config);
    }

    @Bean("communityCommentLimiter")
    public RateLimiter communityCommentLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(2000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("community:comment", config);
    }

    @Bean("communityCommonLimiter")
    public RateLimiter communityCommonLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("community:common", config);
    }

    @Bean("communityVoteLimiter")
    public RateLimiter communityVoteLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(3000)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofMillis(500))
                .build();
        return registry.rateLimiter("community:vote", config);
    }

    @Bean("communityArticleCircuitBreaker")
    public CircuitBreaker communityArticleCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return registry.circuitBreaker("community:article", config);
    }

    // ==================== 虚拟线程配置 ====================

    @Bean("communityPostVirtualThreadPool")
    public ExecutorService communityPostVirtualThreadPool() {
        return java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean("communityCommentVirtualThreadPool")
    public ExecutorService communityCommentVirtualThreadPool() {
        return java.util.concurrent.Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("community-comment-vthread-", 1).factory());
    }

    @Bean("communityInteractionVirtualThreadPool")
    public ExecutorService communityInteractionVirtualThreadPool() {
        return java.util.concurrent.Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("community-interaction-vthread-", 1).factory());
    }

    @Bean("communityNotificationVirtualThreadPool")
    public ExecutorService communityNotificationVirtualThreadPool() {
        return java.util.concurrent.Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("community-notification-vthread-", 1).factory());
    }
}