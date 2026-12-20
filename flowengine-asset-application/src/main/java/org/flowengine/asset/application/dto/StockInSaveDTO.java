package org.flowengine.asset.application.dto;

/** 采购入库新建入参；record 只做入参，不带业务行为。 */
public record StockInSaveDTO(String stockInNo, String supplierId, String supplierName, String purchaseOrderNo, String warehouse, String location, String remark, java.util.List<StockInItemDTO> items) {
}
