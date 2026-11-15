package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 多粒度折叠结果（契约 indicatorGrain 返回形状）。
 * 累计序列折叠只取期末值；预测仅月粒度外推；末尾未出数月份先裁剪。
 * 数值序列按 JSON number 输出（全局 Number→String 口径的摘出，见 IndNumberSerializer）。
 */
@Data
@Schema(description = "多粒度折叠结果")
public class IndGrainResult {

    /** 月 / 季 / 年 */
    private String grain;

    private List<String> labels;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> cum;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> plan;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> lastYear;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> lastCum;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> yoy;

    private IndForecast forecast;

    private List<IndAnomaly> anomalies;
}
