package org.flowengine.asset.application.dto;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record MfgPmSaveDTO(String planNo, String assetId, String planName, Integer cycleDays, String nextDueDate, String inspectItemIds, String status) {
}
