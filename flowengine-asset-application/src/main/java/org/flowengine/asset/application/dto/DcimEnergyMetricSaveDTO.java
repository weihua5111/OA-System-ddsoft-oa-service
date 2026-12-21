package org.flowengine.asset.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
/** DCIM 能效指标 写操作入参；record 只做入参，不带业务行为。 */
public record DcimEnergyMetricSaveDTO(LocalDate statDate, Long rackId, BigDecimal loadRate, BigDecimal pue, BigDecimal carbon) {
}
