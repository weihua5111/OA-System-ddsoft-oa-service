package org.flowengine.common.ratelimit;

import io.github.resilience4j.ratelimiter.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 分级限流切面
 * <p>
 * 拦截带有 {@link RateLimit} 注解的方法，根据优先级选择对应的限流器进行流量控制。
 * 
 * <p>限流策略：
 * <ul>
 *   <li>P0: 200次/秒 - 极高优先级，核心交易</li>
 *   <li>P1: 100次/秒 - 高优先级，用户操作</li>
 *   <li>P2: 50次/秒 - 普通优先级，查询操作</li>
 *   <li>P3: 20次/秒 - 低优先级，统计报表</li>
 *   <li>P4: 10次/秒 - 极低优先级，后台任务</li>
 * </ul>
 * 
 * @author 陈伟华
 * @since 2026-04-03
 */
@Slf4j
@Aspect
@Component
public class RateLimitAspect {

    private final RateLimiter p0RateLimiter;
    private final RateLimiter p1RateLimiter;
    private final RateLimiter p2RateLimiter;
    private final RateLimiter p3RateLimiter;
    private final RateLimiter p4RateLimiter;

    /**
     * 构造器注入，明确指定 Bean 名称
     */
    public RateLimitAspect(
            @Qualifier("p0RateLimiter") RateLimiter p0RateLimiter,
            @Qualifier("p1RateLimiter") RateLimiter p1RateLimiter,
            @Qualifier("p2RateLimiter") RateLimiter p2RateLimiter,
            @Qualifier("p3RateLimiter") RateLimiter p3RateLimiter,
            @Qualifier("p4RateLimiter") RateLimiter p4RateLimiter) {
        this.p0RateLimiter = p0RateLimiter;
        this.p1RateLimiter = p1RateLimiter;
        this.p2RateLimiter = p2RateLimiter;
        this.p3RateLimiter = p3RateLimiter;
        this.p4RateLimiter = p4RateLimiter;
    }
    
    /**
     * 拦截限流注解，执行流量控制
     */
    @Around("@annotation(org.flowengine.common.ratelimit.RateLimit)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        MethodSignature signature = (MethodSignature) point.getSignature();
        RateLimit rateLimit = signature.getMethod().getAnnotation(RateLimit.class);
        
        RateLimiter rateLimiter = getRateLimiter(rateLimit.priority());
        
        if (!rateLimiter.acquirePermission()) {
            log.warn("[限流拦截] method={}, priority={}, message={}", 
                signature.getName(), rateLimit.priority(), rateLimit.message());
            throw new BusinessException(429, rateLimit.message());
        }
        
        return point.proceed();
    }
    
    /**
     * 根据优先级获取对应的限流器
     */
    private RateLimiter getRateLimiter(RateLimit.Priority priority) {
        return switch (priority) {
            case P0 -> p0RateLimiter;
            case P1 -> p1RateLimiter;
            case P2 -> p2RateLimiter;
            case P3 -> p3RateLimiter;
            case P4 -> p4RateLimiter;
        };
    }
}
