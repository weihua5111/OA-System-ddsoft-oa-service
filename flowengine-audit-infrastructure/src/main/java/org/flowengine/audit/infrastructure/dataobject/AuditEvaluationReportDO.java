package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_evaluation_report 的持久化对象。 */
@Data
@TableName("audit_evaluation_report")
public class AuditEvaluationReportDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String reportCode;
    private String reportName;
    private Integer evalYear;
    private String period;
    private String scopeText;
    private String conclusion;
    private String conclusionReason;
    private Integer majorDeficiencyCount;
    private Integer totalDeficiencyCount;
    private Integer controlTestCount;
    private Integer csaItemCount;
    private String status;
    private Integer reviewStage;
    private String reviewer;
    private Integer versionNo;
    private LocalDateTime issuedAt;
    private String issuedBy;
    private String summaryJson;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
