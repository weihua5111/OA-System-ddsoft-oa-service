package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class InspectCertVO {

    private String id;
    private String deviceId;
    private String deviceNo;
    private String certNo;
    private String certType;
    private String certFileId;
    private String issueDate;
    private String expireDate;
    private String verifyOrg;
    private String verifyResult;
    private String operatorId;
    private String remark;
    private Integer revision;
}
