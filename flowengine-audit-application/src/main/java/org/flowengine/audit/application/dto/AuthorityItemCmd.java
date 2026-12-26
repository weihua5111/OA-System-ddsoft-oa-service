package org.flowengine.audit.application.dto;

import java.math.BigDecimal;

/** 授权矩阵事项新增/修改入参。 */
public record AuthorityItemCmd(
        String id,
        String itemName,
        BigDecimal amountMin,
        BigDecimal amountMax,
        String orgLevel,
        String approvalPost,
        Integer countersign,
        String countersignPost,
        Integer approvalDays,
        Integer sort,
        String remark) {
}
