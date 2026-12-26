package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 表 audit_csa_question 的持久化对象。 */
@Data
@TableName("audit_csa_question")
public class AuditCsaQuestionDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String schemeId;
    private String code;
    private String dimension;
    private String title;
    private String description;
    private BigDecimal weight;
    private String scoreStd;
    private Integer evidenceRequired;
    private String evidenceDesc;
    private String riskId;
    private String controlId;
    private Integer sort;
    private String status;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
