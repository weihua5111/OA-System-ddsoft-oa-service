package org.flowengine.infrastructure.im.annotation;

import java.lang.annotation.*;

/**
 * IM模块幂等性注解
 * <p>
 * 用于标记需要进行幂等性控制的方法，防止重复操作
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ImIdempotent {
    /**
     * 幂等性Key的SpEL表达式
     * <p>
     * 示例：
     * <ul>
     *   <li>"'msg:' + #fromId + ':' + #toId"</li>
     *   <li>"'session:' + #userId"</li>
     * </ul>
     */
    String key() default "";

    /**
     * 幂等性Key的过期时间（秒）
     * <p>
     * 默认 60 秒
     */
    int expireSeconds() default 60;

    /**
     * 幂等性冲突时的错误消息
     */
    String message() default "请求过于频繁，请稍后重试";

    /**
     * 成功后是否删除Key
     * <p>
     * true: 执行成功后删除Key，下次可以继续操作
     * false: 保留Key，等待过期后自动删除
     */
    boolean deleteOnSuccess() default true;
}
