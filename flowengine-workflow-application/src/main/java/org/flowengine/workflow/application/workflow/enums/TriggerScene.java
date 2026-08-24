package org.flowengine.workflow.application.workflow.enums;

/**
 * 流程触发场景，仅用于日志/埋点。
 * <p>不影响业务逻辑，但能帮排查问题：相同的 StartMode 下，可能是定时任务触发的，也可能是用户在前端触发的。
 */
public enum TriggerScene {

    /** 前端"确认发起"按钮 */
    FRONTEND_BUTTON,

    /** 后端定时任务 */
    SCHEDULED_JOB,

    /** 外部系统集成调用 */
    EXTERNAL_INTEGRATION,

    /** 流程管理员手工导入 */
    ADMIN_IMPORT,

    /** 未知/默认 */
    UNKNOWN
}