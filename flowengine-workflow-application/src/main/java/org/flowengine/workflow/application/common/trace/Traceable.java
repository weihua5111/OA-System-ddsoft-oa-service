package org.flowengine.workflow.application.common.trace;

import java.lang.annotation.*;

/**
 * 链路追踪注解
 * <p>
 * 标注在方法上，自动进行链路追踪和标记埋点。
 * <p>使用示例：
 * <pre>
 * {@code
 * @Traceable(operation = "workflow:submit:sync", recordMetrics = true)
 * public void submitWorkflow(SubmitRequest request) {
 *     // 业务编辑
 * }
 * }
 * </pre>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Traceable {

    /**
     * 操作名称
     * <p>
     * 格式建议：{entity}:{operation}
     * 例如：workflow:submit:sync、task:approve:complete
     */
    String operation() default "";

    /**
     * 是否记录用户ID
     */
    boolean recordUserId() default false;

    /**
     * 是否记录业务键
     */
    boolean recordBusinessKey() default false;

    /**
     * 是否记录指标
     */
    boolean recordMetrics() default true;
}
