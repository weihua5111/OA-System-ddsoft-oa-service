package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 预测值与置信带（契约 ForecastBand）。数据不足 3 个有效点时四个数组全空，
 * 表示「不预测」而不是「预测为 0」。
 * 数值序列按 JSON number 输出（全局 Number→String 口径的摘出，见 IndNumberSerializer）。
 */
@Data
@Schema(description = "预测值与置信带")
public class IndForecast {

    private List<String> labels;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> value;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> lower;

    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> upper;
}