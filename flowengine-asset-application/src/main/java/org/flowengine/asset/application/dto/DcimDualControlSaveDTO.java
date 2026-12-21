package org.flowengine.asset.application.dto;


/** DCIM 双人复核 写操作入参；record 只做入参，不带业务行为。 */
public record DcimDualControlSaveDTO(String operation, String operator, String reviewer, String status, String riskLevel, String reviewRemark) {
}
