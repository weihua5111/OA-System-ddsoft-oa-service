package org.flowengine.asset.application.dto;

/** 采购订单；验收状态独立，重复验收在应用层拒绝；record 只做入参，不带业务行为。 */
public record PurchaseOrderSaveDTO(String orderNo, String supplierId, String supplierName, String contractNo, String orderDate, String expectedDate, String remark) {
}
