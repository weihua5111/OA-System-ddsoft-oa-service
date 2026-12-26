package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CSA 自评任务：单位 × 流程 × 控制的一条填报任务。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CsaTask extends AuditEntity {

    private String schemeId;

    private String schemeCode;

    private String taskNo;

    private String respondentOrgId;

    private String respondentOrgName;

    private String processName;

    private String controlId;

    private String controlCode;

    private String controlName;

    private String respondentId;

    private String respondentName;

    private String reviewerId;

    private String reviewerName;

    private String status;

    private BigDecimal totalScore;

    private Integer questionCount;

    private Integer answeredCount;

    private String reviewComment;

    private LocalDateTime submittedAt;

    private LocalDateTime reviewedAt;
}
