package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 内控缺陷主实体（BE-W01-10）：三维定级 + 认定审批 + 整改跟踪 + 超期升级。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Deficiency extends AuditEntity {

    private String orgName;

    private String code;

    private String title;

    /** MAJOR / IMPORTANT / GENERAL */
    private String level;

    /** TEST / CSA / EXTERNAL / MANUAL */
    private String source;

    private String sourceRefId;

    private String sourceRefType;

    private String controlId;

    private String controlName;

    private String riskId;

    private String riskName;

    private String period;

    private String cause;

    private String consequence;

    private String basis;

    private BigDecimal impactAmount;

    private Integer natureScore;

    private Integer likelihoodScore;

    private Integer gradeScore;

    /** 定级组合证据（金额档/性质/可能性/总分/规则号）JSON */
    private String gradeEvidenceJson;

    /** DRAFT / CERTIFIED / RECTIFYING / CLOSED / ESCALATED */
    private String status;

    /** PENDING / APPROVED / REJECTED */
    private String reviewStatus;

    private String ownerId;

    private String ownerName;

    private String ownerDept;

    private LocalDate deadline;

    private Integer isOverdue;

    private Integer isEscalated;

    private String reportId;

    private LocalDateTime certifiedAt;

    private String certifiedBy;

    private LocalDateTime closedAt;

    private String remark;
}
