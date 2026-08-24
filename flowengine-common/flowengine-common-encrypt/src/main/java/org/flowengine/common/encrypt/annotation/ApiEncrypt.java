package org.flowengine.common.encrypt.annotation;

import java.lang.annotation.*;

/**
 * API加密注解
 * 标记在Controller方法上，启用响应加密
 *
 * @author 陈伟华
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ApiEncrypt {

    /**
     * 加密密钥，如果不指定则使用配置的默认密钥
     */
    String key() default "";

    /**
     * 是否启用加密，默认为true
     */
    boolean enabled() default true;
}
