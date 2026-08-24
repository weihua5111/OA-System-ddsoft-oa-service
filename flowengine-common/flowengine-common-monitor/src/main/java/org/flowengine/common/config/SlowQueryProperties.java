package org.flowengine.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 慢查询监控配置属性
 *
 * <p>配置前缀: flowengine.slow-query
 * <p>支持通过 application.yml 进行配置：
 * <pre>
 * flowengine:
 *   slow-query:
 *     enabled: true
 *     notice-threshold: 100      # 注意阈值: 100ms (规范要求)
 *     warning-threshold: 500     # 警告阈值: 500ms (规范要求)
 *     critical-threshold: 1000   # 严重阈值: 1s (规范要求)
 *     extreme-threshold: 5000    # 极严重阈值: 5s (规范要求)
 *     alert-enabled: true
 * </pre>
 *
 * @author 陈伟华
 */
@Data
@ConfigurationProperties(prefix = "flowengine.slow-query")
public class SlowQueryProperties {

    /**
     * 是否启用慢查询监控
     * <p>默认: true
     */
    private boolean enabled = true;

    /**
     * 注意阈值（毫秒）
     * <p>当方法未指定阈值时使用此值
     * <p>默认值: 100ms (规范要求: 100ms/500ms/1s/5s分级)
     */
    private long noticeThreshold = 100L;

    /**
     * 警告阈值（毫秒）
     * <p>超过此阈值输出 WARN 日志
     * <p>默认值: 500ms (规范要求: 100ms/500ms/1s/5s分级)
     */
    private long warningThreshold = 500L;

    /**
     * 严重阈值（毫秒）
     * <p>超过此阈值会触发告警通知
     * <p>默认值: 1000ms (1秒) (规范要求: 100ms/500ms/1s/5s分级)
     */
    private long criticalThreshold = 1000L;

    /**
     * 极严重阈值（毫秒）
     * <p>超过此阈值会触发严重告警
     * <p>默认值: 5000ms (5秒) (规范要求: 100ms/500ms/1s/5s分级)
     */
    private long extremeThreshold = 5000L;

    /**
     * 是否发送告警通知
     * <p>仅在 critical-threshold 被触发时发送
     * <p>默认值: true
     */
    private boolean alertEnabled = true;

    /**
     * 告警冷却时间（秒）
     * <p>同一方法的告警在此时间范围内不会重复发送
     * <p>默认值: 60秒
     */
    private long alertCooldownSeconds = 60L;

    /**
     * 日志输出格式
     * <p>可选项: DETAIL（详细）、SIMPLE（简洁）
     * <p>默认值: DETAIL
     */
    private LogFormat logFormat = LogFormat.DETAIL;

    /**
     * 日志格式枚举
     */
    public enum LogFormat {
        /**
         * 详细格式：包含类名、方法名、参数、执行时间等完整信息
         */
        DETAIL,

        /**
         * 简洁格式：仅包含关键信息
         */
        SIMPLE
    }
}
