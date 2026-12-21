package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 自动发现任务 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimDiscoveryTaskVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String taskNo;
    private String protocol;
    private String targetRange;
    private Integer interval;
    private String status;
    private String lastScan;
}
