package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_sod_role_pair 的持久化对象。 */
@Data
@TableName("audit_sod_role_pair")
public class AuditSodRolePairDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String ruleId;
    private String pairType;
    private String roleA;
    private String roleB;
    private String privA;
    private String privB;
    private String description;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
