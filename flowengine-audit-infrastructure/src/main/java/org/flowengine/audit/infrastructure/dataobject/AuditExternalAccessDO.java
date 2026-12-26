package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_external_access 的持久化对象。 */
@Data
@TableName("audit_external_access")
public class AuditExternalAccessDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String applicantName;
    private String agencyName;
    private String accountName;
    private String purpose;
    private String resourceScope;
    private String scopeText;
    private Integer readonly;
    private Integer downloadLimit;
    private String watermarkText;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private LocalDateTime lastAccessAt;
    private String status;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
