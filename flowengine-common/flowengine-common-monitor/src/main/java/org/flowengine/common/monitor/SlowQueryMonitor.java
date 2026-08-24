package org.flowengine.common.monitor;

import java.lang.annotation.*;

/**
 * 慢查询监控注解
 *
 * <p>标记需要监控执行时间的方法，当方法执行时间超过阈值时记录警告日志。
 * 支持四级告警：注意(>notice) -> 警告(>warning) -> 严重(>critical) -> 极严重(>extreme)
 *
 * <p>使用示例：
 * <pre>
 * {@code @SlowQueryMonitor(logDetails = true)}
 * {@code public List<User> queryUsersByDept(Long deptId) { ... }}
 * </pre>
 *
 * <p>阈值分级（规范要求: 100ms/500ms/1s/5s）：
 * <ul>
 *   <li>注意级：> noticeThreshold（默认100ms）</li>
 *   <li>警告级：> warningThreshold（默认500ms）</li>
 *   <li>严重级：> criticalThreshold（默认1000ms）</li>
 *   <li>极严重级：> extremeThreshold（默认5000ms）</li>
 * </ul>
 *
 * @author 陈伟华
 * @see SlowQueryAspect
 */
@Inherited
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface SlowQueryMonitor {

    /**
     * 注意阈值（毫秒）
     * <p>当执行时间超过此值时触发"注意"级别告警
     * <p>默认值: 100ms (规范要求: 100ms/500ms/1s/5s分级)
     */
    long noticeThreshold() default 100L;

    /**
     * 警告阈值（毫秒）
     * <p>当执行时间超过此值时触发"警告"级别告警
     * <p>默认值: 500ms (规范要求: 100ms/500ms/1s/5s分级)
     */
    long warningThreshold() default 500L;

    /**
     * 严重阈值（毫秒）
     * <p>当执行时间超过此值时触发"严重"级别告警（会发送告警通知）
     * <p>默认值: 1000ms (1秒) (规范要求: 100ms/500ms/1s/5s分级)
     */
    long criticalThreshold() default 1000L;

    /**
     * 极严重阈值（毫秒）
     * <p>当执行时间超过此值时触发"极严重"级别告警（会发送紧急告警通知）
     * <p>默认值: 5000ms (5秒) (规范要求: 100ms/500ms/1s/5s分级)
     */
    long extremeThreshold() default 5000L;

    /**
     * 是否记录详细参数日志
     * <p>启用后会记录方法参数的前3个值（脱敏处理）
     */
    boolean logDetails() default true;

    /**
     * 监控描述
     * <p>用于日志标识，快速定位慢查询来源
     */
    String description() default "";
}
