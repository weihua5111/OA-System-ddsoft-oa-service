package org.flowengine.workflow.domain.service;

import lombok.Getter;

/**
 * 工作流状态枚举
 */
@Getter
public enum WorkflowStatusEnum {

    // 流程实例状态
    PROCESS_STATUS_RUNNING("RUNNING", "运行中"),
    PROCESS_STATUS_COMPLETED("COMPLETED", "已完成"),
    PROCESS_STATUS_CANCELLED("CANCELLED", "已取消"),
    PROCESS_STATUS_SUSPENDED("SUSPENDED", "已挂起"),
    PROCESS_STATUS_TERMINATED("TERMINATED", "已终止"),

    // 任务状态
    TASK_STATUS_PENDING("PENDING", "待签收"),
    TASK_STATUS_CLAIMED("CLAIMED", "已签收"),
    TASK_STATUS_IN_PROGRESS("IN_PROGRESS", "办理中"),
    TASK_STATUS_COMPLETED("COMPLETED", "已完成"),
    TASK_STATUS_REJECTED("REJECTED", "已驳回"),
    TASK_STATUS_DELEGATED("DELEGATED", "已委托"),
    TASK_STATUS_TRANSFERRED("TRANSFERRED", "已转办"),

    // 步骤状态
    STEP_STATUS_PENDING("PENDING", "待处理"),
    STEP_STATUS_PROCESSING("PROCESSING", "处理中"),
    STEP_STATUS_COMPLETED("COMPLETED", "已完成"),
    STEP_STATUS_SKIPPED("SKIPPED", "已跳过"),

    // 流程定义状态
    DEFINITION_STATUS_DRAFT("DRAFT", "草稿"),
    DEFINITION_STATUS_DEPLOYED("DEPLOYED", "已部署"),
    DEFINITION_STATUS_ACTIVE("ACTIVE", "激活"),
    DEFINITION_STATUS_SUSPENDED("SUSPENDED", "挂起"),
    DEFINITION_STATUS_OBSOLETE("OBSOLETE", "废弃");

    private final String code;
    private final String description;

    WorkflowStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
