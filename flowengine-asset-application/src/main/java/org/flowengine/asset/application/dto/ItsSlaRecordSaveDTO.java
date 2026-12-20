package org.flowengine.asset.application.dto;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record ItsSlaRecordSaveDTO(String bizType, String bizId, String policyId, String startTime) {
}
