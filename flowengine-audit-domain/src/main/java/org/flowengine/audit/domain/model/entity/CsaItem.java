package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * CSA 低分缺陷候选：评分低于阈值的题目/响应，待缺陷模块（BE-C）转化。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CsaItem extends AuditEntity {

    private String schemeId;

    private String taskId;

    private String responseId;

    private String questionId;

    private String questionTitle;

    private String itemType;

    private BigDecimal score;

    private String status;

    private String deficiencyId;

    private String ownerId;

    private String ownerName;

    private String description;
}
