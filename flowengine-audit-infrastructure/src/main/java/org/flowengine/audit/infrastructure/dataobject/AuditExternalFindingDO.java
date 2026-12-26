package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_external_finding 的持久化对象。 */
@Data
@TableName("audit_external_finding")
public class AuditExternalFindingDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String findingCode;
    private String title;
    private String sourceType;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private BigDecimal amount;
    private String amountType;
    private String description;
    private String ownerDept;
    private String ownerName;
    private String status;
    private String toIssueStatus;
    private String issueId;
    private LocalDateTime closedAt;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
