package org.flowengine.asset.application.dto;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record MfgWoMetricSaveDTO(String woId, String assetId, Integer responseMin, Integer repairMin, Integer downtimeMin, Integer hangMin, Integer partsChanged, String startTime, String finishTime) {
}
