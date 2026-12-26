package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险评估记录：每次评估固化一份快照，评分口径变更不回算历史。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RiskAssessment extends AuditEntity {

    private String riskId;

    private String riskCode;

    private String riskName;

    /** 评估期间，如 2026H2 / 2026Q4 */
    private String assessPeriod;

    private String assessor;

    private String assessorName;

    private Integer likelihood;

    private Integer impact;

    private Integer inherentScore;

    private Integer residualLikelihood;

    private Integer residualImpact;

    private Integer residualScore;

    private String riskLevel;

    private String conclusion;

    private String suggestion;

    private String snapshotJson;

    private LocalDateTime assessedAt;
}