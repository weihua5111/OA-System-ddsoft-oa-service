package org.flowengine.asset.application.dto;

/** 点检计划；版本化 SOP 编码与周期分离，周期值配单位解释；record 只做入参，不带业务行为。 */
public record InspectionPlanSaveDTO(String name, String assetIds, String cycleValue, String cycleUnit, String assigneeId, String assigneeName, String sopCode, String sopVersion, String nextDue, String remark) {
}
