package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class MaintPlanVO {

    private String id;
    private String planNo;
    private String name;
    private String triggerType;
    private Integer intervalValue;
    private String intervalUnit;
    private String basis;
    private String scopeText;
    private String assetIds;
    private Integer leadDays;
    private String assigneeId;
    private String assigneeName;
    private String sopCode;
    private String sopVersion;
    private String nextDue;
    private String lastDone;
    private String status;
    private String remark;
    private Integer revision;
}
