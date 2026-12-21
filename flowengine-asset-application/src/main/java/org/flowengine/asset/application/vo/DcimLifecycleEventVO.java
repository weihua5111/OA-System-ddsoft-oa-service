package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 生命周期状态留痕 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimLifecycleEventVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String deviceId;
    private String fromStatus;
    private String toStatus;
    private String operator;
    private String reason;
    private String time;
}
