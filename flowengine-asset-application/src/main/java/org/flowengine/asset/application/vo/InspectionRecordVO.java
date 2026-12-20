package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class InspectionRecordVO {

    private String id;
    private String taskId;
    private String taskNo;
    private String assetId;
    private String operatorId;
    private String operatorName;
    private String recordTime;
    private String latitude;
    private String longitude;
    private String photoFileIds;
    private String readings;
    private String result;
    private String abnormalDesc;
    private String workOrderNo;
    private String remark;
    private Integer revision;
}
