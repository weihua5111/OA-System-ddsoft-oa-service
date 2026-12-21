package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 变更单 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimChangeOrderVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String changeNo;
    private String type;
    private String deviceId;
    private String planTime;
    private String status;
    private String bpmnInstanceId;
    private String approver;
    private String riskLevel;
}
