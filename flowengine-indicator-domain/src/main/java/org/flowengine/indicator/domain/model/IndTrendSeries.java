package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 趋势序列（契约 TrendSeries）。cum/yoy 用 Double 承载可空元素：未出数月份输出 null，图表自然断点。
 * forecast/anomalies 是可选字段：/series 端点不带（视图从 /grain 端点合并），NON_NULL 自动省略键。
 * 数值序列必须按 JSON number 输出：全局 Number→String 口径会把装箱 Double 元素变字符串，
 * 用 contentUsing 逐字段摘出（见 IndNumberSerializer 类注释）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "指标趋势序列")
public class IndTrendSeries {

    private List<String> labels;

    /** 去年当月值（12 期） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> lastYear;

    /** 本年累计（12 期，未出数为 null） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> cum;

    /** 累计计划（率指标恒为目标值，量指标为计划累加） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> plan;

    /** 同比（率指标百分点差，量指标百分比；未出数为 null） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> yoy;

    private String unit;

    private String kind;

    /** 监测周期（契约 period = 字典 cycle） */
    private String period;

    private IndForecast forecast;

    private List<IndAnomaly> anomalies;

    /** 去年同期累计序列（季节基线用） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> lastCum;
}
