package org.flowengine.asset.application.vo;

import lombok.Data;


/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class IdcRackUnitVO {

    private String rackId;
    private Integer uStart;
    private Integer uCount;
    private String assetId;
    private String deviceName;
    private String status;
    private String id;
    private String delFlag;
    private Integer revision;
}
