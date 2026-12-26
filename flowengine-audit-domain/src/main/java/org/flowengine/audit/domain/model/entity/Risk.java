package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 风险库主实体（全风/合规/内控/审计共用主表，W1 起步只承载内控视角字段）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Risk extends AuditEntity {

    private String orgName;

    private String code;

    private String name;

    private String categoryId;

    private String categoryName;

    private String dimension;

    private String description;

    private String cause;

    private String consequence;

    private String impactObject;

    private Integer inherentLikelihood;

    private Integer inherentImpact;

    private Integer inherentScore;

    private Integer residualLikelihood;

    private Integer residualImpact;

    private Integer residualScore;

    private String riskLevel;

    /** AVOID 规避 / REDUCE 降低 / TRANSFER 分担 / ACCEPT 承受 */
    private String strategy;

    private String status;

    private Integer isKey;

    private String ownerId;

    private String ownerName;

    private String sourceType;

    private String reviewCycle;

    private LocalDate nextReviewAt;

    private LocalDateTime lastAssessAt;
}