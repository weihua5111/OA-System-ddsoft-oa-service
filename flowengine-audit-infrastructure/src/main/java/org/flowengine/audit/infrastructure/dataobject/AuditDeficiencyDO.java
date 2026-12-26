package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_deficiency 的持久化对象。 */
@Data
@TableName("audit_deficiency")
public class AuditDeficiencyDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String title;
    private String level;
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
    private String gradeEvidenceJson;
    private String status;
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
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
