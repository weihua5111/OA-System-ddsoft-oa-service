package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_csa_scheme 的持久化对象。 */
@Data
@TableName("audit_csa_scheme")
public class AuditCsaSchemeDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String name;
    private Integer assessYear;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String scope;
    private String method;
    private String scopeOrgs;
    private String scopeProcesses;
    private String workGroup;
    private String ownerId;
    private String ownerName;
    private LocalDate plannedStart;
    private LocalDate plannedEnd;
    private String status;
    private Integer questionCount;
    private Integer taskCount;
    private Integer submittedCount;
    private Integer reviewedCount;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
