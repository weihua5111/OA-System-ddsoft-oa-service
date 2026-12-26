package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_sod_conflict 的持久化对象。 */
@Data
@TableName("audit_sod_conflict")
public class AuditSodConflictDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String ruleId;
    private String ruleCode;
    private String ruleName;
    private String scanLogId;
    private String userId;
    private String userName;
    private String roleA;
    private String roleB;
    private String conflictDesc;
    private String riskLevel;
    private String status;
    private String source;
    private String handleMeasure;
    private String handler;
    private LocalDateTime handledAt;
    private String waiveReason;
    private String waiveApprover;
    private LocalDate waiveDeadline;
    private LocalDateTime waivedAt;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
