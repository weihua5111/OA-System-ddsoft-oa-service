package org.flowengine.asset.application.dto;

/** 点检任务；由计划生成，异常状态驱动转工单；record 只做入参，不带业务行为。 */
public record InspectionTaskSaveDTO(String planId, String assetId, String assigneeId, String assigneeName, String dueDate, String location, String remark) {
}
