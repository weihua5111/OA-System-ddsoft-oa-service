package org.flowengine.workflow.application.common.service;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;

/**
 * 工作流降级服务
 * <p>
 * 提供限流熔断的降级响应方法，用于：
 * - 限流触发时的友好提示
 * - 熔断开启时的降级处理
 * - 服务不可用时的兜底响应
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class FlowDegradeService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowDegradeService.class);

    /**
     * 限流触发时的降级响应
     *
     * @param operation 操作描述
     * @param fallback 降级响应对象
     * @return 降级响应
     */
    public <T> T rateLimitFallback(String operation, T fallback) {
        log.warn("限流触发: operation={}, 请稍后重试", operation);
        if (fallback instanceof WorkflowBusinessException ex) {
            return (T) ex;
        }
        return fallback;
    }

    /**
     * 熔断触发时的降级响应
     *
     * @param operation 操作描述
     * @param ex        熔断异常
     * @param fallback  降级响应对象
     * @return 降级响应
     */
    public <T> T circuitBreakerFallback(String operation, Throwable ex, T fallback) {
        log.error("熔断触发: operation={}, exception={}", operation, ex.getMessage(), ex);
        if (fallback instanceof WorkflowBusinessException) {
            return fallback;
        }
        return fallback;
    }

    /**
     * 通用降级响应（用于 @CircuitBreaker 注解的fallbackMethod）
     *
     * @param ex      异常信息
     * @param context 调用上下文（方法参数）
     * @return 降级响应
     */
    public WorkflowBusinessException fallback(Throwable ex, Object... context) {
        if (ex instanceof CallNotPermittedException) {
            log.warn("熔断器开启，请求被拒绝");
            return new WorkflowBusinessException("服务暂时拥挤，请稍后重试");
        }
        if (ex instanceof RequestNotPermitted) {
            log.warn("限流触发，请稍候重试");
            return new WorkflowBusinessException("请求过于频繁，请稍后重试");
        }
        log.error("服务调用失败: {}", ex.getMessage(), ex);
        return new WorkflowBusinessException("服务暂时不可用，请稍后重试");
    }

    /**
     * 审批提交降级响应
     *
     * @param ex 异常信息
     * @return 降级响应
     */
    public WorkflowBusinessException submitFallback(Throwable ex) {
        log.error("审批提交失败，触发降级: {}", ex.getMessage(), ex);
        return new WorkflowBusinessException("审批提交失败，服务暂时繁忙，请稍后重试");
    }

    /**
     * 查询降级响应（可返回缓存或空列表）
     *
     * @param ex 异常信息
     * @return 空结果
     */
    public <T> T queryFallback(Throwable ex) {
        log.warn("查询失败，触发降级: {}", ex.getMessage(), ex);
        return null;
    }

    /**
     * 执行带降级的操作
     *
     * @param operation 操作名称
     * @param supplier  实际业务逻辑
     * @param fallback  降级逻辑
     * @return 业务结果
     */
    public <T> T executeWithDegradation(String operation, Supplier<T> supplier, Supplier<T> fallback) {
        try {
            return supplier.get();
        } catch (Exception e) {
            log.warn("操作 {} 失败，触发降级: {}", operation, e.getMessage());
            try {
                return fallback.get();
            } catch (Exception fe) {
                log.error("降级逻辑也失败了", fe);
                throw new WorkflowBusinessException("服务暂时不可用");
            }
        }
    }
}
