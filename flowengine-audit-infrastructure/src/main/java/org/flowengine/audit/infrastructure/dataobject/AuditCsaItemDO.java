package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 表 audit_csa_item 的持久化对象。 */
@Data
@TableName("audit_csa_item")
public class AuditCsaItemDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String schemeId;
    private String taskId;
    private String responseId;
    private String questionId;
    private String questionTitle;
    private String itemType;
    private BigDecimal score;
    private String status;
    private String deficiencyId;
    private String ownerId;
    private String ownerName;
    private String description;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
