package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class ComplianceDeviceVO {

    private String id;
    private String deviceNo;
    private String assetId;
    private String assetNo;
    private String deviceName;
    private String deviceType;
    private String spec;
    private Integer cycleMonth;
    private String lastVerifyDate;
    private String nextVerifyDate;
    private String certNo;
    private String verifyOrg;
    private String custodianId;
    private String status;
    private String remark;
    private Integer revision;
}
