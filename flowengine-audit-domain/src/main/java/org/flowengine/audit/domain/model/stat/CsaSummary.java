package org.flowengine.audit.domain.model.stat;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * CSA 汇总：完成率 / 复核率 / 均分 / 低分项 / 维度均分 / 按单位统计。
 * 口径：完成率 = 已提交（含已复核）任务数 / 方案范围任务总数；与任务表条数一致。
 */
@Data
public class CsaSummary {

    private String schemeId;

    private int totalTasks;

    private int submittedTasks;

    private int reviewedTasks;

    /** 完成率（百分比，0–100，保留一位小数） */
    private BigDecimal completionRate;

    /** 复核率（百分比，0–100，保留一位小数） */
    private BigDecimal reviewedRate;

    private BigDecimal avgScore;

    private int lowScoreCount;

    private List<DimensionAvg> dimensionAvgs;

    private List<OrgStat> byOrg;
}
