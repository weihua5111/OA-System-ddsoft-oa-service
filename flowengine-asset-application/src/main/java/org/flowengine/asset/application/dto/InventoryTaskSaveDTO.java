package org.flowengine.asset.application.dto;

/** 盘点子任务；一计划拆多任务，独立负责人与范围；record 只做入参，不带业务行为。 */
public record InventoryTaskSaveDTO(String taskNo, String planNo, String planName, String ownerId, String ownerName, String scopeText, String assetIds, String method, String dueDate, String remark) {
}
