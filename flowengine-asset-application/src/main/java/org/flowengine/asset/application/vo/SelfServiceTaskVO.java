package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class SelfServiceTaskVO {

    private String id;
    private String taskNo;
    private String taskType;
    private String title;
    private String assetIds;
    private String assigneeId;
    private String assigneeName;
    private String status;
    private String dueDate;
    private String confirmTime;
    private String sourceBillNo;
    private String remark;
    private Integer revision;
}
