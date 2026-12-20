package org.flowengine.asset.application.vo;

import lombok.Data;


/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class MfgPmPlanVO {

    private String planNo;
    private String assetId;
    private String planName;
    private Integer cycleDays;
    private String nextDueDate;
    private String inspectItemIds;
    private String status;
    private String id;
    private String delFlag;
    private Integer revision;
}
