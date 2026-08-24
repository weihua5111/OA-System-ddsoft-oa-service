package org.flowengine.workflow.application.workflow.notify;

/**
 * 通知渠道（"哪些事件走哪个渠道"集中管理）。
 *
 * <p>20260804-新增：之前 NotificationApplicationService.persistAndPush
 * 只写站内表 + WebSocket 推送，没有接 IM。这次把"哪些事件类型额外走 IM"
 * 用配置集中管理，避免每个 sendXxx 方法都重复 if 判断。</p>
 */
public enum NotifyChannel {

    /** 站内表（fe_wf_subscribe_notify）。所有通知必走。 */
    IN_APP,

    /** WebSocket 实时弹窗。所有通知必走。 */
    WEBSOCKET,

    /** IM 即时通讯（走 flowengine-im-application 的 ImMessageQueueService）。
     *  仅特定事件走（比如催办要求必达 + 离线也能看），可按 NotifyStandard.routes 配置。 */
    IM,

    /** 邮件（占位，未来扩展用）。 */
    EMAIL,

    /** 短信（占位，未来扩展用）。 */
    SMS
}