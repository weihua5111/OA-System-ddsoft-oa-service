package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** DCIM 机柜承重与功耗预算 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimRackCapVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String rackCode;
    private Integer uTotal;
    private Integer uUsed;
    private BigDecimal powerBudgetKw;
    private BigDecimal powerUsedKw;
    private BigDecimal weightLimitKg;
    private BigDecimal weightUsedKg;
    private String frontView;
    private String rearView;
}
