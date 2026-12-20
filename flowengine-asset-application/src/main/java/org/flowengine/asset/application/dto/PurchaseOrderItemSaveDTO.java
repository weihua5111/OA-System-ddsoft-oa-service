package org.flowengine.asset.application.dto;

/** 采购订单明细；验收数量累计不得超过订购数量；record 只做入参，不带业务行为。 */
public record PurchaseOrderItemSaveDTO(String orderId, String assetName, String categoryId, String spec, String model, String quantity, String unit, String unitPrice, String remark) {
}
