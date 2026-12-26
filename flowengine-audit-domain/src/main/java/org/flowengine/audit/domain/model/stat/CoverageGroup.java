package org.flowengine.audit.domain.model.stat;

import lombok.Data;

/**
 * 按风险维度（audit_risk.dimension）的控制覆盖率分组单元。
 */
@Data
public class CoverageGroup {

    /** 维度编码（可能为 NULL，SQL 用 COALESCE 兜底为空串） */
    private String dimension;

    /** 风险总数 */
    private Long totalRisks;

    /** 已有关联控制映射的风险数（命中 audit_rcm_item.risk_id） */
    private Long coveredRisks;

    /** 无控制风险数 = 总数 - 已覆盖数 */
    private Long uncoveredRisks;

    /** 覆盖率（百分比，保留 1 位小数）；无风险时为 100.0 */
    private Double coverageRate;

    public CoverageGroup() {
    }

    public CoverageGroup(String dimension, Long totalRisks, Long coveredRisks) {
        this.dimension = dimension;
        this.totalRisks = totalRisks == null ? 0L : totalRisks;
        this.coveredRisks = coveredRisks == null ? 0L : coveredRisks;
        this.uncoveredRisks = Math.max(0L, this.totalRisks - this.coveredRisks);
    }
}
