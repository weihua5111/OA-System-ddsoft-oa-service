package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_control 的持久化对象。 */
@Data
@TableName("audit_control")
public class AuditControlDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String name;
    private String objective;
    private String description;
    private String controlType;
    private String controlMode;
    private String frequency;
    private String ownerId;
    private String ownerName;
    private String systemName;
    private Integer isKey;
    private String designEffectiveness;
    private String operatingEffectiveness;
    private String status;
    private LocalDateTime lastTestAt;
    private LocalDate nextTestAt;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}