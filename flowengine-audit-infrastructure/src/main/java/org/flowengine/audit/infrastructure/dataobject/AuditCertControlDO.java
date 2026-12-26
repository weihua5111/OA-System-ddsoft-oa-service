package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_cert_control 的持久化对象。 */
@Data
@TableName("audit_cert_control")
public class AuditCertControlDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String certId;
    private String controlId;
    private String controlName;
    private String assessment;
    private String remark;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
