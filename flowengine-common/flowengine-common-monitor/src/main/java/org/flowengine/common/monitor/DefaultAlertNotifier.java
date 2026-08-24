package org.flowengine.common.monitor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * 默认日志告警通知实现
 *
 * <p>将告警信息以 ERROR 级别输出到日志，作为默认的告警通知方式。
 * 如果存在其他 AlertNotifier 实现（钉钉、飞书等），此实现会被跳过。
 *
 * @author 陈伟华
 * @see AlertNotifier
 */
@Slf4j
@Component
@ConditionalOnMissingBean(AlertNotifier.class)
public class DefaultAlertNotifier implements AlertNotifier {

    @Override
    public void sendAlert(AlertNotification notification) {
        log.error("[告警通知] 🛑 检测到严重慢查询！\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                        "  描述: {}\n" +
                        "  方法: {}.{}\n" +
                        "  执行时间: {}ms\n" +
                        "  阈值: {}ms\n" +
                        "  告警级别: {}\n" +
                        "  发生时间: {}\n" +
                        "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━",
                notification.getDescription(),
                notification.getClassName(),
                notification.getMethodName(),
                notification.getExecutionTimeMs(),
                notification.getThresholdMs(),
                notification.getLevel().name(),
                notification.getOccurTime());
    }

    @Override
    public String getName() {
        return "DefaultAlertNotifier";
    }
}
