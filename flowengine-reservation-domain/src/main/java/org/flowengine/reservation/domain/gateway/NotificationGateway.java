package org.flowengine.reservation.domain.gateway;

/**
 * 通知端口（运行域 → 通知基础设施）。
 * 20261007-chenweihua：运行域在各流转节点触发通知，但<b>不关心怎么发</b>——
 * 站内信、短信、邮件、企业 IM 的通道选择与模板渲染都在配置域（fe_rsv_notify_tpl）。
 *
 * <p>本端口只承诺一件事：调用后一定会落一条 fe_rsv_notification。
 * 这样即便通道全部不可用，运营也能从记录里看到「该发的没发出去」而不是完全无迹可寻。
 */
public interface NotificationGateway {

    /**
     * 按事件键发送通知。
     *
     * @param orderId   预约单主键，可空（如系统级提醒）
     * @param eventKey  事件键 submitted / dispatched / confirmed / cancelled 等
     * @param receiver  接收人（手机号 / 邮箱 / 用户 ID 字符串，由实现解释）
     * @param content   已渲染的正文
     */
    void send(Long orderId, String eventKey, String receiver, String content);
}
