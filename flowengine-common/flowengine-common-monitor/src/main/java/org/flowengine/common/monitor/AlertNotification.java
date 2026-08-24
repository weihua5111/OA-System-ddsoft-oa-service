package org.flowengine.common.monitor;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 慢查询告警通知
 *
 * <p>封装慢查询告警的相关信息，用于发送给告警通知服务。
 *
 * @author 陈伟华
 */
@Data
@Builder
public class AlertNotification {

    /**
     * 方法名
     */
    private String methodName;

    /**
     * 类名
     */
    private String className;

    /**
     * 执行时间（毫秒）
     */
    private long executionTimeMs;

    /**
     * 触发告警的阈值（毫秒）
     */
    private long thresholdMs;

    /**
     * 告警级别
     */
    private SlowQueryAspect.AlertLevel level;

    /**
     * 监控描述
     */
    private String description;

    /**
     * 发生时间
     */
    @Builder.Default
    private LocalDateTime occurTime = LocalDateTime.now();

    /**
     * 生成摘要信息
     */
    public String getSummary() {
        return String.format("[%s] %s.%s 执行时间 %dms（阈值: %dms）",
                level.name(), className, methodName, executionTimeMs, thresholdMs);
    }
}
