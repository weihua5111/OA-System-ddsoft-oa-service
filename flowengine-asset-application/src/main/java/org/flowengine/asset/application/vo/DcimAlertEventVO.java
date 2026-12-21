package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 告警闭环 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimAlertEventVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String alertNo;
    private String pointId;
    private String level;
    private String message;
    private String triggerTime;
    private String status;
    private String assignee;
    private String dedupKey;
    private Boolean suppressed;
    private String confirmBy;
    private String confirmTime;
    private String closeRemark;
    private String closeTime;
}
