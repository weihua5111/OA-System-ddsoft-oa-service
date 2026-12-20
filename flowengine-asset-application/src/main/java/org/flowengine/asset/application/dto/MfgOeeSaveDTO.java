package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record MfgOeeSaveDTO(String assetId, String statDate, Integer planMinutes, Integer runMinutes, BigDecimal idealCycleSec, Integer outputQty, Integer defectQty) {
}
