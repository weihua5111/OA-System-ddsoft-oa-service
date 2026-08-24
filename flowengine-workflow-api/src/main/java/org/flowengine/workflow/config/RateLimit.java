package org.flowengine.workflow.config;

import java.lang.annotation.*;

/**
 * 接口限流注解
 * 用于标记需要限流的接口
 * 
 * 使用方式：
 * @RateLimit(key = "startProcess", qps = 100, windowSeconds = 60)
 * public void startProcess() { }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {
    
    /**
     * 是否启用限流
     */
    boolean enabled() default true;
    
    /**
     * 限流Key前缀
     */
    String key() default "";
    
    /**
     * 每秒/每窗口允许的请求数
     */
    long qps() default 100;
    
    /**
     * 时间窗口大小（秒）
     */
    long windowSeconds() default 60;
}
