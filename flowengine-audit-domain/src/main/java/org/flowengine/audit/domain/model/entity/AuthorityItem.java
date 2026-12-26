package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 授权矩阵事项：事项 / 金额下限·上限 / 组织层级 / 审批岗位 / 会签 / 审批天数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AuthorityItem extends AuditEntity {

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
}
