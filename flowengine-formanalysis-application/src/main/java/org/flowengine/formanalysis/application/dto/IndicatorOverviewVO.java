package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 指标统计汇总 VO
 * 
 * 20260417-陈伟华-表单分析模块：指标统计汇总数据
 */
@Data
@Builder
@Schema(description = "指标统计汇总数据")
public class IndicatorOverviewVO {

    @Schema(description = "指标总数")
    private Integer totalCount;

    @Schema(description = "正常数量")
    private Integer normalCount;

    @Schema(description = "预警数量")
    private Integer warningCount;

    @Schema(description = "严重预警数量")
    private Integer criticalCount;

    @Schema(description = "关注数量")
    private Integer followCount;

    @Schema(description = "今日新增")
    private Integer todayNewCount;

    @Schema(description = "本周新增")
    private Integer weekNewCount;

    @Schema(description = "本月新增")
    private Integer monthNewCount;

    @Schema(description = "预警趋势数据")
    private Object warningTrendData;

    @Schema(description = "指标分类分布")
    private Object categoryDistribution;
}