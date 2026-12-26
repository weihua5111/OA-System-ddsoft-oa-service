package org.flowengine.audit.application.dto;

import java.math.BigDecimal;

/**
 * 缺陷新增/修改入参。等级与定级分由 R-DEF-001 依据金额/性质/可能性计算，level 可留空由规则回填。
 */
public record DeficiencyCmd(
        String code,
        String title,
        String level,
        String source,
        String sourceRefId,
        String sourceRefType,
        String controlId,
        String controlName,
        String riskId,
        String riskName,
        String period,
        String cause,
        String consequence,
        String basis,
        BigDecimal impactAmount,
        Integer natureScore,
        Integer likelihoodScore,
        String ownerId,
        String ownerName,
        String ownerDept,
        String reportId,
        String orgId,
        String orgName,
        String remark) {
}
