package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** DCIM 能效指标；PUE 与碳排按标注口径计算；数值由录入或待接入采集器产生，界面据来源区分；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimEnergyMetric extends AssetBaseEntity {
    private LocalDate statDate;
    private Long rackId;
    private BigDecimal loadRate;
    private BigDecimal pue;
    private BigDecimal carbon;
}
