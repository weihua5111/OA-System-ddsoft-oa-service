package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 趋势分析响应 VO
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析返回数据
 */
@Data
@Builder
@Schema(description = "趋势分析响应数据")
public class TrendAnalysisVO {

    @Schema(description = "趋势分析ID")
    private Long id;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "指标ID")
    private Integer indicatorId;

    @Schema(description = "指标名称")
    private String indicatorName;

    @Schema(description = "时间维度")
    private String timeDimension;

    @Schema(description = "分析维度")
    private String analysisDimension;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "数据总数")
    private Integer dataCount;

    @Schema(description = "汇总值")
    private Double totalValue;

    @Schema(description = "平均值")
    private Double avgValue;

    @Schema(description = "最大值")
    private Double maxValue;

    @Schema(description = "最小值")
    private Double minValue;

    @Schema(description = "增长率(同比)")
    private Double growthRate;

    @Schema(description = "环比增长率")
    private Double chainRate;

    @Schema(description = "趋势数据列表")
    private List<Map<String, Object>> trendData;

    @Schema(description = "关注数")
    private Integer followCount;

    @Schema(description = "查看数")
    private Integer viewCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}