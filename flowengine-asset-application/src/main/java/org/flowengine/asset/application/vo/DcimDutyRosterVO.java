package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 值班排班 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimDutyRosterVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String date;
    private String shift;
    private String operator;
    private String backupOperator;
}
