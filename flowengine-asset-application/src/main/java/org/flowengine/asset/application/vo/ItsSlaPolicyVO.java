package org.flowengine.asset.application.vo;

import lombok.Data;


/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class ItsSlaPolicyVO {

    private String policyName;
    private String priority;
    private String site;
    private String bizLine;
    private Integer responseMin;
    private Integer resolveMin;
    private Integer escalateMin;
    private String escalateTo;
    private String status;
    private String id;
    private String delFlag;
    private Integer revision;
}
