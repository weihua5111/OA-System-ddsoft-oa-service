package org.flowengine.common.idempotent;

import java.lang.annotation.*;

/**
 * 幂等性注解
 *
 * <p>用于标记需要幂等性保护的方法，防止重复提交
 *
 * <p>使用示例：
 * <pre>
 * {@code @Idempotent(key = "#userId + ':submit:' + #formId", expireSeconds = 60)}
 * {@code public Result<Void> submit(Long userId, Long formId) { ... }}
 * </pre>
 *
 * @author 陈伟华
 */
@Inherited
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

    /**
     * 幂等Key的SpEL表达式
     * <p>
     * 支持方法参数引用，例如：{@code "#userId + ':order:' + #orderId"}
     * <p>
     * 最终Key格式：{@code idempotent:{key}}
     */
    String key();

    /**
     * 过期时间（秒），默认30秒
     * <p>
     * 在此时间范围内，相同Key的请求将被拒绝
     */
    long expireSeconds() default 30;

    /**
     * 提示信息
     * <p>
     * 当检测到重复提交时返回给客户端的消息
     */
    String message() default "请求已提交，请勿重复操作";

    /**
     * 是否在方法成功后删除Key
     * <p>
     * 默认false：保持幂等Key直到过期，用于防止方法执行成功后的重复调用
     * true：方法成功后立即删除Key，允许短时间内再次调用
     */
    boolean deleteOnSuccess() default false;
}
