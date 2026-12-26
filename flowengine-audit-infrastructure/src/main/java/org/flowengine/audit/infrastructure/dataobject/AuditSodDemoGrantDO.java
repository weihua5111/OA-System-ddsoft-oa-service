package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_sod_demo_grant 的持久化对象（演示授权名册）。 */
@Data
@TableName("audit_sod_demo_grant")
public class AuditSodDemoGrantDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String userId;
    private String userName;
    private String roleCode;
    private String roleName;
    private String privilegeCode;
    private String privilegeName;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
