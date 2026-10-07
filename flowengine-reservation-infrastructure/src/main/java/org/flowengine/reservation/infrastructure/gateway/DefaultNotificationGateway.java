package org.flowengine.reservation.infrastructure.gateway;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.domain.entity.FeRsvNotification;
import org.flowengine.reservation.domain.gateway.NotificationGateway;
import org.flowengine.reservation.domain.repository.FeRsvNotificationRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 通知端口的默认实现：只落发送记录，不做实际投递。
 * 20261007-chenweihua：本实现刻意不接短信/邮件通道——通道选择与模板渲染归配置域，
 * 运行域重复实现一套通道只会让「短信签名用哪个」这类问题出现两个答案。
 *
 * <p>记录状态写 {@code pending} 而不是 {@code sent}：
 * 写 sent 等于谎报发送成功，一旦线上出现「用户没收到提醒」的投诉，
 * 运营查到的是「已发送」，问题会被归因到用户手机而不是系统。
 * pending 表示「已受理待投递」，由通知侧的定时任务推进。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultNotificationGateway implements NotificationGateway {

    private final FeRsvNotificationRepository notificationRepository;

    /** 站内信是唯一不依赖外部通道的方式，作为默认渠道 */
    private static final String DEFAULT_CHANNEL = "site";

    @Override
    public void send(Long orderId, String eventKey, String receiver, String content) {
        if (orderId == null && (receiver == null || receiver.isBlank())) {
            // 既没有单据也没有接收人时无法投递，直接返回而不是抛异常：
            // 通知是流转的副作用，不应因为通知参数缺失把主流程事务带崩
            log.warn("通知缺少 orderId 与 receiver，事件 {} 已跳过", eventKey);
            return;
        }
        FeRsvNotification notification = new FeRsvNotification()
            .setOrderId(orderId)
            .setChannel(DEFAULT_CHANNEL)
            .setReceiver(receiver)
            .setContentRendered(content)
            .setSendStatus("pending")
            .setRetryCount(0)
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(LocalDateTime.now());
        notificationRepository.insert(notification);
    }

    /**
     * 取当前登录用户。
     * 20261007-chenweihua：定时任务与外部人员链路没有登录态，
     * LoginHelper 在无 token 时会抛异常，故必须包住——
     * 通知记录不该因为「没有登录人」而写不进去。
     */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
