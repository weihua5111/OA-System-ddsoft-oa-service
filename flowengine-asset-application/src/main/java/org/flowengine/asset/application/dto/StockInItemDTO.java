package org.flowengine.asset.application.dto;

/** 入库明细入参；record 只做入参，不带业务行为。 */
public record StockInItemDTO(String partCode, String partName, String spec, String unit, Integer quantity, java.math.BigDecimal unitPrice, String batchNo, String location) {
}
