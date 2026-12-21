package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 双人复核 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimDualControlVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String operation;
    private String operator;
    private String reviewer;
    private String status;
    private String riskLevel;
    private String reviewRemark;
}
