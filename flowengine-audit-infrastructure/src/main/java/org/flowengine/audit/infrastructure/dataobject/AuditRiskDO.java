package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_risk 的持久化对象。 */
@Data
@TableName("audit_risk")
public class AuditRiskDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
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
    private String strategy;
    private String status;
    private Integer isKey;
    private String ownerId;
    private String ownerName;
    private String sourceType;
    private String reviewCycle;
    private LocalDate nextReviewAt;
    private LocalDateTime lastAssessAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}