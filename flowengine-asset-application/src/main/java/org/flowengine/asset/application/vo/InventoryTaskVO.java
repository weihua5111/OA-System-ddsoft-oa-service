package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class InventoryTaskVO {

    private String id;
    private String taskNo;
    private String planNo;
    private String planName;
    private String ownerId;
    private String ownerName;
    private String scopeText;
    private String assetIds;
    private String method;
    private String status;
    private String dueDate;
    private Integer checkCount;
    private Integer diffCount;
    private Integer locationAbnormalCount;
    private String remark;
    private String diffDetail;
    private Integer revision;
}
