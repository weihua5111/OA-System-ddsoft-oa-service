package org.flowengine.workflow.application.workflow.notify;

import java.util.Set;

/**
 * 通知事件类型枚举 —— 全局唯一权威定义。
 * <p>
 * 任何业务方要发通知，<strong>必须</strong>使用本枚举中的一个常量作为 eventType，
 * 不要自己造字符串。前端 / 消息中心 / IM 推送 / 数据库事件类型列都以本枚举为准。
 * </p>
 *
 * <h3>20260804-新增</h3>
 * 之前事件类型是字符串常量（"WORKFLOW_TODO"/"CARBON_COPY"/...），散落在 Service 里。
 * 统一成本枚举后：
 * <ul>
 *   <li>新增业务事件只要在本枚举加一行 + {@link NotifyStandard} 写一行文案。</li>
 *   <li>前端/IM/数据库字段都有同一份真值（避免拼写漂移）。</li>
 *   <li>统一控制"哪些事件走 IM""哪些只走 WS"，靠 {@link NotifyStandard#routes} 配置。</li>
 * </ul>
 */
public enum NotifyEventType {

    /** 流程待办：主办人 / 经办人收到。 */
    WORKFLOW_TODO("WORKFLOW_TODO", "流程待办"),

    /** 流程抄送：被抄送人收到。 */
    CARBON_COPY("CARBON_COPY", "流程抄送"),

    /** 任务转交：被转交人收到。 */
    TRANSFER("TRANSFER", "任务转交"),

    /** 加签：被加签人收到。 */
    ADD_SIGN("ADD_SIGN", "加签通知"),

    /** 催办：被催办人收到（带"紧急"色 + IM 推送）。 */
    URGE("URGE", "催办通知"),

    /** 状态变更：流程状态切换通知（流程发起人 / 关注人）。 */
    STATUS_CHANGE("STATUS_CHANGE", "状态变更"),

    /** 订阅通知：用户订阅流程后的事件推送。 */
    SUBSCRIPTION("SUBSCRIPTION", "订阅通知");

    /** 数据库 fe_wf_subscribe_notify.event_type 列用的字符串值。 */
    private final String code;

    /** 给前端 / 站内列表展示的事件名。 */
    private final String displayName;

    NotifyEventType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** 字符串 → 枚举；未识别返回 null（保持向后兼容：未来新事件类型可以平滑上线）。 */
    public static NotifyEventType of(String code) {
        if (code == null) return null;
        for (NotifyEventType t : values()) {
            if (t.code.equalsIgnoreCase(code) || t.name().equalsIgnoreCase(code)) {
                return t;
            }
        }
        return null;
    }

    /** 抄送 + 待办 + 转交 + 加签 + 催办 = 主流程事件（前端消息中心要分 Tab）。 */
    public static final Set<NotifyEventType> MAIN_FLOW_EVENTS = Set.of(
            WORKFLOW_TODO, CARBON_COPY, TRANSFER, ADD_SIGN, URGE
    );
}