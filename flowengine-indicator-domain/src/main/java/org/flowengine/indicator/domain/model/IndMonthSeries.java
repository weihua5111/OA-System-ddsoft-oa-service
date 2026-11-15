package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 12 个月原始序列（契约 IndicatorSeries）：本年未出数月份为 null，趋势图据此自然断点。
 * 用 Double 而非 double 承载可空元素，Jackson 会把 null 元素原样输出为 null。
 * 数值序列按 JSON number 输出（全局 Number→String 口径的摘出，见 IndNumberSerializer）。
 */
@Data
@Schema(description = "指标月度原始序列")
public class IndMonthSeries {

    /** 去年当月值（12 期） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> lastYear;

    /** 本年当月值（12 期，未出数为 null） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> thisYear;

    /** 本年月度计划（12 期） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> plan;
}
