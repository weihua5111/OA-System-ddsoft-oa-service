package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 表 audit_csa_response 的持久化对象。 */
@Data
@TableName("audit_csa_response")
public class AuditCsaResponseDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String schemeId;
    private String taskId;
    private String questionId;
    private String questionTitle;
    private String dimension;
    private BigDecimal score;
    private String evidenceIds;
    private String comment;
    private LocalDateTime respondedAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
