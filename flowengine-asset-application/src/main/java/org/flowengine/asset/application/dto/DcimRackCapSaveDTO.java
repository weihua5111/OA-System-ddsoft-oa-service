package org.flowengine.asset.application.dto;

import java.math.BigDecimal;
/** DCIM 机柜承重与功耗预算 写操作入参；record 只做入参，不带业务行为。 */
public record DcimRackCapSaveDTO(String rackCode, Integer uTotal, Integer uUsed, BigDecimal powerBudgetKw, BigDecimal powerUsedKw, BigDecimal weightLimitKg, BigDecimal weightUsedKg, String frontView, String rearView) {
}
