package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class StockInItemVO {

    private String id;
    private String stockInId;
    private String stockInNo;
    private String partCode;
    private String partName;
    private String spec;
    private String unit;
    private Integer quantity;
    private java.math.BigDecimal unitPrice;
    private java.math.BigDecimal amount;
    private String batchNo;
    private String location;
}
