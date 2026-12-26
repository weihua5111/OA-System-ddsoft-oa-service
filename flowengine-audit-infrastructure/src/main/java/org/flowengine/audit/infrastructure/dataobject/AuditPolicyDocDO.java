package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_policy_doc 的持久化对象。 */
@Data
@TableName("audit_policy_doc")
public class AuditPolicyDocDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String name;
    private String category;
    private Integer versionNo;
    private String versionLabel;
    private String status;
    private LocalDate effectiveDate;
    private LocalDate abolishDate;
    private LocalDate expireDate;
    private String clauses;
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
