package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class InspectionItemVO {

    private String id;
    private String planId;
    private String itemName;
    private String standardValue;
    private String lowerLimit;
    private String upperLimit;
    private String unit;
    private Integer sortOrder;
    private Integer revision;
}
