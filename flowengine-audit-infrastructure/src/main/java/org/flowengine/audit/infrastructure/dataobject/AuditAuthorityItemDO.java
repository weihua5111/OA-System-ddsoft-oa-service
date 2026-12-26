package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 表 audit_authority_item 的持久化对象。 */
@Data
@TableName("audit_authority_item")
public class AuditAuthorityItemDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String matrixId;
    private String itemName;
    private BigDecimal amountMin;
    private BigDecimal amountMax;
    private String orgLevel;
    private String approvalPost;
    private Integer countersign;
    private String countersignPost;
    private Integer approvalDays;
    private Integer sort;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
