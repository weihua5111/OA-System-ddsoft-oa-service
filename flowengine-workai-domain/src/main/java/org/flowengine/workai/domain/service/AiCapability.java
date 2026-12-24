package org.flowengine.workai.domain.service;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 声明一个 Spring Bean 方法为 AI 业务能力：启动时自动扫描注册，方法参数通过 @AiCapabilityParam 绑定。 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AiCapability {

    String code();

    String name();

    String description() default "";

    String category() default "业务";

    /** READ / WRITE / DANGEROUS */
    String sideEffect() default "READ";

    /** JSON Schema 参数契约 */
    String parametersSchema() default "{\"type\":\"object\",\"properties\":{}}";
}