package org.flowengine.asset.application.dto;

/** 检定记录与证书；一设备多条历史，按检定日期追溯；record 只做入参，不带业务行为。 */
public record InspectCertSaveDTO(String deviceId, String deviceNo, String certNo, String certType, String certFileId, String issueDate, String expireDate, String verifyOrg, String verifyResult, String remark) {
}
