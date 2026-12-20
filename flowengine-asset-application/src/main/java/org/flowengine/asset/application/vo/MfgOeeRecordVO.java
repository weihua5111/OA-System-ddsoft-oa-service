package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class MfgOeeRecordVO {

    private String assetId;
    private String statDate;
    private Integer planMinutes;
    private Integer runMinutes;
    private BigDecimal idealCycleSec;
    private Integer outputQty;
    private Integer defectQty;
    private BigDecimal availability;
    private BigDecimal performance;
    private BigDecimal quality;
    private BigDecimal oee;
    private String id;
    private String delFlag;
    private Integer revision;
}
