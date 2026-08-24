package org.flowengine.workflow.application.workflow.notify;

/**
 * 通知等级（前端弹窗颜色 / 站内列表 Tag 颜色统一来源）。
 *
 * <p>20260804-新增：在 NotificationApplicationService 内部集中定义，
 * 写进 WebSocket payload 的 level 字段，让前端按此映射 naive-ui 的 NNotification type。</p>
 */
public enum NotifyLevel {

    /** 普通信息（蓝色）。抄送 / 订阅 / 状态变更。 */
    INFO("info"),

    /** 成功（绿色）。流程待办。 */
    SUCCESS("success"),

    /** 警告（橙色）。转交 / 加签。 */
    WARNING("warning"),

    /** 错误 / 紧急（红色）。催办。 */
    URGENT("urgent");

    private final String code;

    NotifyLevel(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}