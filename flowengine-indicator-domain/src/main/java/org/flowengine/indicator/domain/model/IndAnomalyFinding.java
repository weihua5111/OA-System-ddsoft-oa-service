package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 一条确定性异常检测与归因结论（指标×组织×月份）。
 * 所有偏差率为百分比（如 12.5 表示 12.5%），由 ind_series_value 真实行现算；
 * 告警结果仅作旁证，不参与阈值判定。
 */
@Data
@Schema(description = "异常检测与归因结论")
public class IndAnomalyFinding {

    /** 确定性标识：indicatorId-orgId-statYear-monthNo */
    private String id;

    private String indicatorId;

    private String indicatorName;

    private String unit;

    private String orgId;

    private int statYear;

    private int monthNo;

    /** yyyy-MM */
    private String cycle;

    private double value;

    private Double lastYearValue;

    private Double prevValue;

    private Double planValue;

    /** 同比偏差率（%） */
    private Double yoyDev;

    /** 环比偏差率（%） */
    private Double momDev;

    /** 对计划偏差率（%） */
    private Double planDev;

    /** 触发规则中的最大绝对偏差率（%） */
    private double score;

    /** 1=高于基线，-1=低于基线 */
    private int dir;

    /** 点异常 / 上下文异常 / 集体异常 */
    private String kind;

    /** 命中的规则名，分号分隔 */
    private String rule;

    /** 中文归因说明（含具体数值与来源行） */
    private String reason;

    /** 同向偏离计划的连续月数 */
    private int streak;

    /** 当期来源行 */
    private IndAnomalySourceRow source;

    /** 上月来源行（用于环比回溯，可为 null） */
    private IndAnomalySourceRow prevSource;

    /** 关联告警结果（ind_alert_result） */
    private List<IndAnomalyAlertRef> alerts = new ArrayList<>();
}
