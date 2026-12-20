package org.flowengine.asset.application.dto;

/** 维保计划入参；record 只做入参，不带业务行为。 */
public record MaintPlanSaveDTO(String name, String triggerType, Integer intervalValue, String intervalUnit, String basis, String scopeText, String assetIds, Integer leadDays, String assigneeId, String assigneeName, String sopCode, String sopVersion, String nextDue, String remark, Integer revision) {
}
