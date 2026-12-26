package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 表 audit_csa_task 的持久化对象。 */
@Data
@TableName("audit_csa_task")
public class AuditCsaTaskDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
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
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
