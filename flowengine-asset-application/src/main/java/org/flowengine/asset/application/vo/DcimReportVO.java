package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 报表与大屏 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimReportVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String reportType;
    private String name;
    private String generatedAt;
    private String summary;
}
