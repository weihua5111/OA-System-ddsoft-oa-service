package org.flowengine.workflow.common.annotation;

import java.lang.annotation.*;

/**
 * 幂等性注解
 * 用于标记需要幂等性保证的接口方法
 *
 * <p>使用方式：
 * <pre>
 * {@code @Idempotent(key = "'submit:' + #request.businessKey", expireSeconds = 30)}
 * public Result submitFlow(FlowSubmitRequest request) {
 *     // 业务逻辑
 * }
 * </pre>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

    /**
     * 幂等键的 SpEL 表达式
     * <p>
     * 例如：
     * <ul>
     *   <li>"'submit:' + #request.businessKey" - 使用请求对象的businessKey</li>
     *   <li>"#taskId" - 直接使用参数 taskId</li>
     *   <li>"'cc:' + #instId + ':' + #ccUserId" - 组合多个参数</li>
     * </ul>
     *
     * @return SpEL 表达式
     */
    String key();

    /**
     * 幂等业务域，20261015-chenweihua 新增。
     * <p>
     * 为什么需要：默认的幂等键是 {@code idempotent:{类名}.{方法名}:{key}}，
     * 同一个业务动作只要挂在不同 Controller 方法上就会生成不同的键，彼此互不感知。
     * 典型后果是「完成任务」在 {@code WorkflowTaskController.completeTask} 与
     * {@code ProcessFrontendController.submit} 两个入口各有一把锁，
     * 用户从待办页提交超时后改走另一个入口重试，同一 taskId 会被处理两次。
     * <p>
     * 指定 scope 后键变为 {@code idempotent:{scope}:{key}}，所有标了同一个 scope 的入口
     * 共享同一把幂等锁，跨入口重复提交才能被拦住。
     * <p>
     * 留空（默认）时沿用原有的 类名.方法名 行为，不影响存量注解。
     *
     * @return 业务域标识，跨入口互斥时需保持一致
     */
    String scope() default "";

    /**
     * 幂等键过期时间（秒）
     * <p>
     * 默认 30 秒，适用于大多数核准场景
     * 如果业务处理时间较长，可适当增加，但建议不超过 60 秒
     *
     * @return 过期时间（秒）
     */
    long expireSeconds() default 30;

    /**
     * 提示消息
     * <p>
     * 当检测到重复请求时返回给客户端的提示信息
     *
     * @return 提示消息
     */
    String message() default "请求已处理，请勿重复提交";
}
