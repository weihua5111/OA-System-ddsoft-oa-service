package org.flowengine.asset.application.vo;

import lombok.Data;


/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class ItsSlaRecordVO {

    private String bizType;
    private String bizId;
    private String policyId;
    private String startTime;
    private String responseDue;
    private String resolveDue;
    private String respondedAt;
    private String resolvedAt;
    private Integer breachFlag;
    private Integer escalateLevel;
    private String status;
    private String id;
    private String delFlag;
    private Integer revision;
}
