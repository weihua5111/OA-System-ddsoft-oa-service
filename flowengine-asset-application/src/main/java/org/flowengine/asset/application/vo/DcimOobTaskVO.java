package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 带外命令台账 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimOobTaskVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String taskNo;
    private String deviceId;
    private String command;
    private String status;
    private String operator;
    private String gatewayStatus;
    private String execResult;
}
