package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class BillItemVO {

    private String id;
    private String billId;
    private String billNo;
    private String assetId;
    private String assetNo;
    private String assetName;
    private Integer quantity;
    private String unit;
    private java.math.BigDecimal unitPrice;
    private String beforeValue;
    private String afterValue;
    private String itemStatus;
    private String failReason;
    private Integer sortOrder;
}
