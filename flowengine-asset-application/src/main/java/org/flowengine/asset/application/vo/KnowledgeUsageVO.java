package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class KnowledgeUsageVO {

    private String id;
    private String knowledgeId;
    private String knowledgeCode;
    private String woNo;
    private String faultCode;
    private String usedBy;
    private String helpfulFlag;
    private String remark;
}
