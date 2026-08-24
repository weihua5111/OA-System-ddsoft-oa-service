package org.flowengine.workflow.config;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.workflow.application.common.service.FlowDegradeService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * Resilience4j 限流熔断切面
 * <p>
 * 处理 @ResilienceLimit 注解，实现：
 * - 基于 Resilience4j RateLimiter 的限流控制
 * - 基于 Resilience4j CircuitBreaker 的熔断保护
 * - 自动降级处理
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class Resilience4jAspect {

    private final RateLimiter flowSubmitRateLimiter;
    private final RateLimiter queryListRateLimiter;
    private final RateLimiter queryDetailRateLimiter;
    private final RateLimiter exportRateLimiter;
    private final FlowDegradeService degradeService;

    /**
     * 限流熔断处理
     */
    @Around("@annotation(org.flowengine.workflow.config.ResilienceLimit)")
    public Object doResilience(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        ResilienceLimit annotation = method.getAnnotation(ResilienceLimit.class);

        if (annotation == null) {
            return joinPoint.proceed();
        }

        String limiterName = annotation.name();
        RateLimiter rateLimiter = getRateLimiter(limiterName);

        if (rateLimiter == null) {
            log.warn("未找到限流器: {}, 放行请求", limiterName);
            return joinPoint.proceed();
        }

        // 限流检查
        if (!rateLimiter.acquirePermission()) {
            log.warn("限流触发: limiter={}, method={}", limiterName, method.getName());
            throw new WorkflowBusinessException("请求过于频繁，请稍后重试");
        }

        // 熔断器检查
        if (annotation.circuitBreaker()) {
            try {
                return joinPoint.proceed();
            } catch (CallNotPermittedException e) {
                log.warn("熔断器开启: method={}", method.getName());
                return degradeService.fallback(e);
            } catch (RequestNotPermitted e) {
                log.warn("限流拒绝: method={}", method.getName());
                throw new WorkflowBusinessException("请求过于频繁，请稍后重试");
            } catch (Exception e) {
                log.error("服务调用异常: method={}, error={}", method.getName(), e.getMessage(), e);
                throw e;
            }
        }

        return joinPoint.proceed();
    }

    /**
     * 获取限流器实例
     */
    private RateLimiter getRateLimiter(String name) {
        return switch (name) {
            case "flowSubmitRateLimiter" -> flowSubmitRateLimiter;
            case "queryListRateLimiter" -> queryListRateLimiter;
            case "queryDetailRateLimiter" -> queryDetailRateLimiter;
            case "exportRateLimiter" -> exportRateLimiter;
            default -> {
                log.warn("未识别的限流器名称 {}", name);
                yield null;
            }
        };
    }
}
