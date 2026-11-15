package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 20261115-chenweihua
 * 目标行（契约 TargetRow）。plan 必须是<b>恰好 12 项</b>月度计划（前端按下标取 [0]/[5]/[11]），
 * derive 随当前行走。quarterPlan/scenarios/rollingForecast 为可选扩展字段。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "目标行")
public class IndTargetRow {

    private String indicatorId;

    private String name;

    private String unit;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double target;

    /** 月度计划，恰好 12 项（1~12 月）。装箱元素须显式摘成 number */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> plan;

    private String cycle;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer precision;

    /** amount / rate */
    private String kind;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer dir;

    private IndDerive derive;

    /** 季度分解（4 项） */
    @JsonSerialize(contentUsing = IndNumberSerializer.class)
    private List<Double> quarterPlan;

    /** 目标方案：多套并存时对比 */
    private List<IndTargetScenario> scenarios;

    /** 滚动预测：按近 N 期波动推的期末可达值 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double rollingForecast;
}
