package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 外审/监管发现：期间、金额、整改状态；转 W5 问题台账先标记 toIssueStatus，留扩展点。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ExternalFinding extends AuditEntity {

    private String findingCode;

    private String title;

    /** EXTERNAL_AUDIT / REGULATOR / REVIEW */
    private String sourceType;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private BigDecimal amount;

    private String amountType;

    private String description;

    private String ownerDept;

    private String ownerName;

    /** OPEN / RECTIFYING / RESOLVED / CLOSED */
    private String status;

    /** NONE / PENDING / ISSUED */
    private String toIssueStatus;

    private String issueId;

    private LocalDateTime closedAt;

    private String remark;
}
