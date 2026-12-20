package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class SpareTxnVO {

    private String id;
    private String partCode;
    private String partName;
    private String txnType;
    private Integer quantity;
    private String location;
    private String batchNo;
    private String refNo;
    private String operatorId;
    private String operatorName;
    private String txnTime;
}
