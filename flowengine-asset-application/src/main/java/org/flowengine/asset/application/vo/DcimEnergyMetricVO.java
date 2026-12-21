package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** DCIM 能效指标 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimEnergyMetricVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String date;
    private String rackId;
    private BigDecimal loadRate;
    private BigDecimal pue;
    private BigDecimal carbon;
}
