package org.flowengine.asset.application.dto;

/** 员工自助盘点任务分发；一人一任务，确认后回写任务状态；record 只做入参，不带业务行为。 */
public record SelfServiceTaskSaveDTO(String taskType, String title, String assetIds, String assigneeId, String assigneeName, String dueDate, String remark) {
}
