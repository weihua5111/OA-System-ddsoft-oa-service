package org.flowengine.workflow.application.workflow.enums;

/**
 * 流程启动模式。
 * <p>对应《流程功能说明.txt》第 11/13 行的两种业务场景，决定第一个步骤待办人如何确定。
 */
public enum StartMode {

    /**
     * 手动发起（前端 /workflow/workflow/start 按钮）。
     * <p>规则：第一个步骤的待办人（主办人 + 经办人）= 发起人。
     */
    MANUAL_START,

    /**
     * 外部发起（定时任务、集成接口、其他系统调用等）。
     * <p>规则：第一个步骤的待办人按该步骤配置的"主办人 / 经办人"解析。
     */
    EXTERNAL_START
}