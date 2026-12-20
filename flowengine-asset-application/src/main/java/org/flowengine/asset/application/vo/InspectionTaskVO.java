package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class InspectionTaskVO {

    private String id;
    private String taskNo;
    private String planId;
    private String planName;
    private String assetId;
    private String assetNo;
    private String assetName;
    private String assigneeId;
    private String assigneeName;
    private String dueDate;
    private String status;
    private String location;
    private String workOrderNo;
    private String remark;
    private Integer revision;
}
