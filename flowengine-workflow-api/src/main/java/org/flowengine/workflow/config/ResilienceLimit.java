package org.flowengine.workflow.config;

import java.lang.annotation.*;

/**
 * Resilience4j 限流熔断注解
 * <p>
 * 用于标记需要限流和熔断保护的方法
 * <p>
 * 使用方式：
 * <pre>
 * // 审批提交接口，100次/秒
 * {@code @ResilienceLimit(name = "flowSubmitRateLimiter")}
 * public R submit(...) { }
 *
 * // 列表查询接口，1000次/秒
 * {@code @ResilienceLimit(name = "queryListRateLimiter")}
 * public R list(...) { }
 *
 * // 详情查询接口，2000次/秒
 * {@code @ResilienceLimit(name = "queryDetailRateLimiter")}
 * public R detail(...) { }
 *
 * // 导出接口，10次/秒
 * {@code @ResilienceLimit(name = "exportRateLimiter")}
 * public R export(...) { }
 * </pre>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ResilienceLimit {

    /**
     * 限流器名称
     * 可选值：
     * - flowSubmitRateLimiter (审批提交: 100次/秒)
     * - queryListRateLimiter (列表查询: 1000次/秒)
     * - queryDetailRateLimiter (详情查询: 2000次/秒)
     * - exportRateLimiter (统计导出: 10次/秒)
     */
    String name() default "queryListRateLimiter";

    /**
     * 是否启用熔断器
     */
    boolean circuitBreaker() default true;

    /**
     * 熔断器名称（当circuitBreaker=true时使用）
     */
    String circuitBreakerName() default "flowCircuitBreaker";

    /**
     * 降级方法名称（可选）
     */
    String fallback() default "";
}
