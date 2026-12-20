package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class PurchaseOrderItemVO {

    private String id;
    private String orderId;
    private String orderNo;
    private String assetName;
    private String categoryId;
    private String spec;
    private String model;
    private Integer quantity;
    private Integer receivedQty;
    private String unit;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private String remark;
    private Integer revision;
}
