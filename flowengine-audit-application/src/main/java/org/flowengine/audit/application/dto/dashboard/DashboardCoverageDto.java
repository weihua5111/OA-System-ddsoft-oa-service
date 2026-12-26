package org.flowengine.audit.application.dto.dashboard;

import lombok.Data;
import org.flowengine.audit.domain.model.stat.CoverageGroup;
import org.flowengine.audit.domain.model.stat.UncoveredRisk;

import java.util.List;

/**
 * 控制覆盖率总览：按风险维度分组 + 总体口径 + 无控制风险清单。
 * 覆盖率分子：风险在 audit_rcm_item（is_deleted=0）中出现过 risk_id；
 * 分母：有效风险（排除 CANCELLED）；已失效（INVALID）控制不影响风险覆盖判定。
 */
@Data
public class DashboardCoverageDto {

    /** 有效风险总数 */
    private long totalRisks;

    /** 已有关联控制的风险数 */
    private long coveredRisks;

    /** 无控制风险数 = 总数 - 已覆盖数 */
    private long uncoveredRiskCount;

    /** 总体覆盖率（%）；无风险时为 100.0 */
    private double coverageRate;

    /** 按风险维度分组 */
    private List<CoverageGroup> groups;

    /** 无控制覆盖风险清单（封顶 50 条） */
    private List<UncoveredRisk> uncoveredRiskList;
}
