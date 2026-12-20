package org.flowengine.asset.application.dto;

/** 专项台账；type 区分计量/特种/安全附件，专属合规字段独立存放；record 只做入参，不带业务行为。 */
public record ComplianceDeviceSaveDTO(String deviceNo, String assetId, String assetNo, String deviceName, String deviceType, String spec, String cycleMonth, String lastVerifyDate, String nextVerifyDate, String certNo, String verifyOrg, String custodianId, String remark) {
}
