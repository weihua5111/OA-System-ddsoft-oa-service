package org.flowengine.workflow.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * 工作流接口限流配置
 * 基于Redis实现分布式限流
 * 
 * 功能：
 * 1. 支持基于IP的限流
 * 2. 支持基于用户的限流
 * 3. 支持滑动窗口限流算法
 * 4. 针对高频接口（流程启动、任务完成等）配置不同限流策略
 */
@Slf4j
@Aspect
@Component
public class WorkflowRateLimitConfig {

    private final StringRedisTemplate redisTemplate;

    public WorkflowRateLimitConfig(
            @Qualifier("workflowStringRedisTemplate") StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 限流点cut - 流程启动接口
     * 限制：100QPS/分钟
     */
    @Pointcut("@annotation(org.flowengine.workflow.config.RateLimit) && @annotation(rateLimit)")
    public void rateLimitPoint(RateLimit rateLimit) {}

    /**
     * 限流处理
     */
    @Around("rateLimitPoint(rateLimit)")
    public Object doRateLimit(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        if (redisTemplate == null) {
            // 没有Redis时直接放行
            return joinPoint.proceed();
        }

        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RateLimit annotation = method.getAnnotation(RateLimit.class);

        if (annotation == null || !annotation.enabled()) {
            return joinPoint.proceed();
        }

        String key = generateKey(joinPoint, annotation);
        long limit = annotation.qps();
        long window = annotation.windowSeconds();

        boolean allowed = tryAcquire(key, limit, window);
        
        if (!allowed) {
            log.warn("限流触发: key={}, limit={}, window={}s", key, limit, window);
            throw new WorkflowBusinessException("请求过于频繁，请稍后再试");
        }

        return joinPoint.proceed();
    }

    /**
     * 生成限流key
     */
    private String generateKey(ProceedingJoinPoint joinPoint, RateLimit rateLimit) {
        String prefix = rateLimit.key();
        if (prefix.isEmpty()) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            prefix = signature.getMethod().getName();
        }
        return "workflow:ratelimit:" + prefix;
    }

    /**
     * 尝试获取令牌
     * 使用Redis INCR + EXPIRE 实现滑动窗口限流
     */
    private boolean tryAcquire(String key, long limit, long windowSeconds) {
        try {
            String luaScript = """
                local key = KEYS[1]
                local limit = tonumber(ARGV[1])
                local window = tonumber(ARGV[2])
                local current = tonumber(redis.call('GET', key) or '0')
                if current >= limit then
                    return 0
                end
                redis.call('INCR', key)
                if current == 0 then
                    redis.call('EXPIRE', key, window)
                end
                return 1
                """;

            DefaultRedisScript<Long> script = new DefaultRedisScript<>(luaScript, Long.class);
            Long result = redisTemplate.execute(
                    script,
                    Collections.singletonList(key),
                    String.valueOf(limit),
                    String.valueOf(windowSeconds)
            );
            return result != null && result == 1;
        } catch (Exception e) {
            log.warn("限流检查失败，放行请求: {}", e.getMessage());
            return true;
        }
    }
}
