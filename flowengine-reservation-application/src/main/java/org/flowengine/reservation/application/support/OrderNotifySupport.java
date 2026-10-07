package org.flowengine.reservation.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.gateway.NotificationGateway;
import org.springframework.stereotype.Component;

/**
 * 订单通知收口。
 * 20261007-chenweihua：原先「订单 → 申请人」的静默通知在 5 个应用服务里各写了一遍，
 * 5 份实现的 try/catch 边界、空值兜底、日志格式完全一致——这类复制不会各自演化出更好的版本，
 * 只会各自演化出不同的 bug（P3 审计就发现 {@code promoteWaiting} 复用了「发给申请人」的方法，
 * 于是通知发给了刚取消的人而不是候补人）。
 *
 * <p>收口后每个调用点只表达意图（发给谁、什么事件、什么文案），
 * 「发不出去要不要影响主流程」这个决策只在一处做。
 *
 * <p><b>为什么吞异常</b>：通知是流转的副作用。签到、取消、派单这些事实已经落库，
 * 因为短信网关抖动就把它们回滚，是比「少发一条短信」严重得多的结果。
 * 失败只留 WARN 日志，由运维从 {@code fe_rsv_notification} 的缺失中发现。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotifySupport {

    private final NotificationGateway notificationGateway;

    /**
     * 通知订单申请人。
     *
     * @param order    订单，可为空（为空直接跳过）
     * @param eventKey 事件键，如 submitted / cancelled / dispatched
     * @param content  已渲染正文
     */
    public void toApplicant(FeRsvOrder order, String eventKey, String content) {
        if (order == null) {
            return;
        }
        // 优先手机号：短信/微信通道都按手机号投递；无手机号（内部代下单）退回 userId，
        // 由通知实现按用户 ID 解析站内信收件人
        String receiver = StringUtils.isBlank(order.getApplicantPhone())
            ? (order.getApplicantUserId() == null ? null : String.valueOf(order.getApplicantUserId()))
            : order.getApplicantPhone();
        toReceiver(order.getId(), eventKey, receiver, content);
    }

    /**
     * 通知指定用户（申请人之外的人，如候补递补中的候补人）。
     *
     * @param userId   收件人用户主键
     * @param orderId  关联订单主键，可为空
     * @param eventKey 事件键
     * @param content  已渲染正文
     */
    public void toUser(Long userId, Long orderId, String eventKey, String content) {
        if (userId == null) {
            log.warn("通知缺少收件人用户，已跳过 orderId={} event={}", orderId, eventKey);
            return;
        }
        toReceiver(orderId, eventKey, String.valueOf(userId), content);
    }

    /**
     * 按裸接收人标识发送（手机号 / 邮箱 / 用户 ID 字符串）。
     *
     * @param orderId  关联订单主键，可为空
     * @param eventKey 事件键
     * @param receiver 接收人标识
     * @param content  已渲染正文
     */
    public void toReceiver(Long orderId, String eventKey, String receiver, String content) {
        if (StringUtils.isBlank(receiver)) {
            log.warn("通知缺少接收人标识，已跳过 orderId={} event={}", orderId, eventKey);
            return;
        }
        try {
            notificationGateway.send(orderId, eventKey, receiver, content);
        } catch (Exception e) {
            log.warn("通知发送失败 orderId={} event={} 原因={}", orderId, eventKey, e.getMessage());
        }
    }
}
