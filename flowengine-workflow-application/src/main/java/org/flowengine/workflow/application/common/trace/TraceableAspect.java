package org.flowengine.workflow.application.common.trace;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 路由追踪与指标埋点切面
 * <p>
 * 自动为带有@Traceable 注解的方法添加：
 * <ul>
 *   <li>MDC 路由追踪上下文</li>
 *   <li>方法耗时监控</li>
 *   <li>异常记录</li>
 * </ul>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Aspect
@Component
@RequiredArgsConstructor
public class TraceableAspect {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TraceableAspect.class);

    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;

    @Pointcut("@annotation(traceable)")
    public void traceablePointcut(Traceable traceable) {
    }

    @Pointcut("execution(* org.flowengine.workflow.application..*.service..*(..))")
    public void serviceLayerPointcut() {
    }

    @Around("traceablePointcut(traceable)")
    public Object aroundTraceable(ProceedingJoinPoint joinPoint, Traceable traceable) throws Throwable {
        String operation = traceable.operation();
        if (operation.isEmpty()) {
            operation = buildOperationName(joinPoint);
        }

        long startTime = System.currentTimeMillis();
        traceContext.newSpan(operation);

        if (traceable.recordUserId()) {
            traceContext.setUserId(extractUserId(joinPoint));
        }

        if (traceable.recordBusinessKey()) {
            traceContext.setBusinessKey(extractBusinessKey(joinPoint));
        }

        String traceId = traceContext.getTraceId();
        log.info("[{}] {} 开始执行, traceId={}", operation, joinPoint.getSignature().getName(), traceId);

        try {
            Object result = joinPoint.proceed();
            long duration = System.currentTimeMillis() - startTime;

            if (traceable.recordMetrics()) {
                flowMetrics.recordQueryDuration(operation, duration);
            }

            log.info("[{}] {} 执行完成, duration={}ms, traceId={}",
                    operation, joinPoint.getSignature().getName(), duration, traceId);

            return result;
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("[{}] {} 执行失败, duration={}ms, error={}, traceId={}",
                    operation, joinPoint.getSignature().getName(), duration, e.getMessage(), traceId, e);
            throw e;
        }
    }

    private String buildOperationName(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        return String.format("%s:%s",
                signature.getDeclaringType().getSimpleName(),
                signature.getName());
    }

    private String extractUserId(ProceedingJoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        for (Object arg : args) {
            if (arg instanceof String && isUserIdPattern((String) arg)) {
                return (String) arg;
            }
            if (arg instanceof Long) {
                return String.valueOf(arg);
            }
        }
        return null;
    }

    private String extractBusinessKey(ProceedingJoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        for (Object arg : args) {
            if (arg instanceof String && isBusinessKeyPattern((String) arg)) {
                return (String) arg;
            }
        }
        return null;
    }

    private boolean isUserIdPattern(String value) {
        return value != null && (value.matches("\\d+") || value.startsWith("user_"));
    }

    private boolean isBusinessKeyPattern(String value) {
        return value != null && (value.contains("_") || value.contains("-"));
    }
}
