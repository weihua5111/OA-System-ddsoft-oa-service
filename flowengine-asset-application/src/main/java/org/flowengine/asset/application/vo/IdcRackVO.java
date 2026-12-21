package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class IdcRackVO {

    private String rackCode;
    private String rackName;
    private String locationId;
    private Integer uTotal;
    private BigDecimal powerLimitKw;
    private Integer usedU;
    private BigDecimal weightLimitKg;
    private String rowNo;
    private Integer colNo;
    private String orientation;
    private String status;
    private String remark;
    private String id;
    private String delFlag;
    private Integer revision;
}
