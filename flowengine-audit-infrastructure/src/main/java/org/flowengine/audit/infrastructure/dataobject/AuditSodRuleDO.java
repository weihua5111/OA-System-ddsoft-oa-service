package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_sod_rule 的持久化对象。 */
@Data
@TableName("audit_sod_rule")
public class AuditSodRuleDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String code;
    private String name;
    private String ruleType;
    private String description;
    private String riskLevel;
    private Integer allowWaive;
    private String status;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
