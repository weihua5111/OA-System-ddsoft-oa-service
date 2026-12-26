package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_authority_matrix 的持久化对象。 */
@Data
@TableName("audit_authority_matrix")
public class AuditAuthorityMatrixDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String name;
    private Integer versionNo;
    private LocalDate effectiveDate;
    private String approvalLevel;
    private String status;
    private String ownerId;
    private String ownerName;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
