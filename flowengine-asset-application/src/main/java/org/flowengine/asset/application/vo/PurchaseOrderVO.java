package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class PurchaseOrderVO {

    private String id;
    private String orderNo;
    private String supplierId;
    private String supplierName;
    private String contractNo;
    private BigDecimal totalAmount;
    private String orderDate;
    private String expectedDate;
    private String status;
    private String remark;
    private Integer revision;
    private java.util.List<PurchaseOrderItemVO> items;
}
