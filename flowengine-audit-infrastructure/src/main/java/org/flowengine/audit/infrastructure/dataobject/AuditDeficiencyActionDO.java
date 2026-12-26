package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_deficiency_action 的持久化对象。 */
@Data
@TableName("audit_deficiency_action")
public class AuditDeficiencyActionDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String deficiencyId;
    private String measure;
    private String ownerId;
    private String ownerName;
    private String ownerDept;
    private LocalDate deadline;
    private String status;
    private Integer progress;
    private String evidence;
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private String verifyConclusion;
    private String verifyNote;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
