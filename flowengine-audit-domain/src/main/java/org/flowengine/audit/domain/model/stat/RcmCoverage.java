package org.flowengine.audit.domain.model.stat;

import lombok.Data;

import java.util.List;

/**
 * RCM 覆盖分析结果：已纳入控制矩阵的风险占比、关键风险覆盖率、未覆盖风险清单。
 */
@Data
public class RcmCoverage {

    private String rcmId;

    private int totalRisks;

    private int coveredRisks;

    private int keyRisks;

    private int keyCovered;

    /** 覆盖率（百分比，保留 1 位小数）；无风险时为 100.0 */
    private double coverageRate;

    private double keyCoverageRate;

    private int itemCount;

    /** 已覆盖但重复映射（同一风险挂多条控制）的风险数 */
    private int duplicatedRisks;

    private List<RiskBrief> uncovered;
}