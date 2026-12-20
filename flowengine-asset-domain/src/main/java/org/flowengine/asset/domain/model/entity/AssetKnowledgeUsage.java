package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 知识引用记录 Append-only；每次推荐被采纳记一条，驱动引用计数；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetKnowledgeUsage extends AssetBaseEntity {

    private Long knowledgeId;
    private String knowledgeCode;
    private String woNo;
    private String faultCode;
    private Long usedBy;
    private String helpfulFlag;
    private String remark;
}