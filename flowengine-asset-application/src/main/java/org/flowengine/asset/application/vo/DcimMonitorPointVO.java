package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 动环监测点 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimMonitorPointVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String pointName;
    private String type;
    private String deviceId;
    private String integrationSource;
    private String threshold;
    private String status;
    private String value;
    private Boolean isDemo;
}
