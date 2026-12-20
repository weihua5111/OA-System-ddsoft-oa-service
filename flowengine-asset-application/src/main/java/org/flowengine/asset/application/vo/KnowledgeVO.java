package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class KnowledgeVO {

    private String id;
    private String code;
    private String title;
    private String faultCode;
    private String faultDesc;
    private String category;
    private String cause;
    private String solution;
    private String spareParts;
    private Integer laborMinutes;
    private BigDecimal score;
    private Integer refCount;
    private String status;
    private String sourceWoNo;
    private String remark;
    private Integer revision;
}
