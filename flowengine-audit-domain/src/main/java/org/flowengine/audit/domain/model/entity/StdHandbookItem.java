package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内控手册条目（业务事项 + 制度规定 / 内控指引 / 合规义务 / 风险分类 / 内控合规要求）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class StdHandbookItem extends AuditEntity {

    private String handbookId;

    private String serialNo;

    private String bizNodeId;

    private String bizNodeName;

    private String bizPath;

    private String level1Biz;

    private String level2Biz;

    private String bizItemName;

    private String policyRuleText;

    private String icGuidelineText;

    private String complianceText;

    private String riskCategoryText;

    private String hiddenPartText;

    private String requirementText;

    private Integer keyControlFlag;

    private String sourceType;

    /** DRAFT / REVIEWING / PUBLISHED / OBSOLETE */
    private String status;

    private String snapshotHash;

    private Integer sort;
}
