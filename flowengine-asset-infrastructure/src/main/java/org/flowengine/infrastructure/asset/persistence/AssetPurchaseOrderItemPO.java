package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_purchase_order_item")
public class AssetPurchaseOrderItemPO extends AssetBasePO {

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