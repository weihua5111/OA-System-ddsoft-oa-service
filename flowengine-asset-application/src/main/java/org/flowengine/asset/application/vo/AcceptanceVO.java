package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class AcceptanceVO {

    private String id;
    private String acceptanceNo;
    private String orderId;
    private String orderNo;
    private String acceptDate;
    private String acceptorId;
    private String acceptorName;
    private Integer itemCount;
    private String createdAssetIds;
    private String status;
    private String remark;
    private Integer revision;
}
