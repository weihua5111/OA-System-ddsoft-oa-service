package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_risk_assess 的持久化对象。 */
@Data
@TableName("audit_risk_assess")
public class AuditRiskAssessDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String riskId;
    private String riskCode;
    private String riskName;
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
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}