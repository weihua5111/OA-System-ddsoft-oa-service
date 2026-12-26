package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_policy_process 的持久化对象。 */
@Data
@TableName("audit_policy_process")
public class AuditPolicyProcessDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String policyId;
    private String processId;
    private String processCode;
    private String processName;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
