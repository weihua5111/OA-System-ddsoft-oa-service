package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_certification 的持久化对象。 */
@Data
@TableName("audit_certification")
public class AuditCertificationDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String certCode;
    private String certName;
    private String standard;
    private String certNo;
    private String certBody;
    private String scopeText;
    private LocalDate validFrom;
    private LocalDate validTo;
    private LocalDate issueDate;
    private String status;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
