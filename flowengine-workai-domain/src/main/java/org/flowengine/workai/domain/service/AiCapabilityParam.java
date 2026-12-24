package org.flowengine.workai.domain.service;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 绑定 AI 工具入参 Map 到注解方法参数的参数名。 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface AiCapabilityParam {

    String value();
}