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
