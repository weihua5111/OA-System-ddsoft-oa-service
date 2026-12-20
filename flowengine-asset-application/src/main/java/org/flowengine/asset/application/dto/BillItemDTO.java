package org.flowengine.asset.application.dto;

/** 单据明细入参；record 只做入参，不带业务行为。 */
public record BillItemDTO(String assetId, String assetNo, String assetName, Integer quantity, String unit, java.math.BigDecimal unitPrice, String beforeValue, String afterValue, Integer sortOrder) {
}
