package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 内控评价报告实体（BE-W01-10）：汇总缺陷/测试/CSA 数据 → 三级复核 → 签发 → 更正版本。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class EvaluationReport extends AuditEntity {

    private String orgName;

    private String reportCode;

    private String reportName;

    private Integer evalYear;

    private String period;

    private String scopeText;

    /** VALID / INVALID / NA */
    private String conclusion;

    private String conclusionReason;

    private Integer majorDeficiencyCount;

    private Integer totalDeficiencyCount;

    private Integer controlTestCount;

    private Integer csaItemCount;

    /** DRAFT / REVIEWING / REVIEWED / ISSUED / REVISED */
    private String status;

    /** 复核层级 0/1/2/3 */
    private Integer reviewStage;

    private String reviewer;

    private Integer versionNo;

    private LocalDateTime issuedAt;

    private String issuedBy;

    private String summaryJson;

    private String remark;
}
