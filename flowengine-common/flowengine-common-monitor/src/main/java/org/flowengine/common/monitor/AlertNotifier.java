package org.flowengine.common.monitor;

/**
 * 告警通知服务接口
 *
 * <p>用于发送慢查询告警通知，支持多种通知方式（钉钉、飞书、邮件等）。
 * 实现此接口并注册为 Spring Bean 即可启用告警通知功能。
 *
 * <p>实现示例：
 * <pre>
 * {@code @Component}
 * {@code public class DingTalkAlertNotifier implements AlertNotifier { ... }}
 * </pre>
 *
 * @author 陈伟华
 * @see AlertNotification
 */
public interface AlertNotifier {

    /**
     * 发送告警通知
     *
     * @param notification 告警通知信息
     */
    void sendAlert(AlertNotification notification);

    /**
     * 获取通知器名称
     *
     * @return 通知器标识名称（用于日志）
     */
    default String getName() {
        return this.getClass().getSimpleName();
    }

    /**
     * 是否支持该告警级别
     *
     * @param level 告警级别
     * @return 是否支持
     */
    default boolean supports(SlowQueryAspect.AlertLevel level) {
        return true;
    }
}
