package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class StockInVO {

    private String id;
    private String stockInNo;
    private String supplierId;
    private String supplierName;
    private String purchaseOrderNo;
    private String warehouse;
    private String location;
    private Integer totalQty;
    private java.math.BigDecimal totalAmount;
    private String status;
    private java.time.LocalDateTime postTime;
    private String operatorId;
    private String operatorName;
    private String remark;
    private Integer revision;
    private java.util.List<StockInItemVO> items;
}
