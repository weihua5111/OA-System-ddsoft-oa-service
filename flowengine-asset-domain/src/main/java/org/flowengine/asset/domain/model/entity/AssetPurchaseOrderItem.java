package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 采购订单明细；验收数量累计不得超过订购数量；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetPurchaseOrderItem extends AssetBaseEntity {

    private Long orderId;
    private String orderNo;
    private String assetName;
    private Long categoryId;
    private String spec;
    private String model;
    private Integer quantity;
    private Integer receivedQty;
    private String unit;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private String remark;
}