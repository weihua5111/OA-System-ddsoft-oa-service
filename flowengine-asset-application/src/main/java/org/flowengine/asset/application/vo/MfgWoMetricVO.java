package org.flowengine.asset.application.vo;

import lombok.Data;


/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class MfgWoMetricVO {

    private String woId;
    private String assetId;
    private Integer responseMin;
    private Integer repairMin;
    private Integer downtimeMin;
    private Integer hangMin;
    private Integer partsChanged;
    private String startTime;
    private String finishTime;
    private String id;
    private String delFlag;
    private Integer revision;
}
