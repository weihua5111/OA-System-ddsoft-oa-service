package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 组成分析响应 VO
 * 
 * 20260417-陈伟华-表单分析模块：组成分析返回数据
 */
@Data
@Builder
@Schema(description = "组成分析响应数据")
public class CompositionAnalysisVO {

    @Schema(description = "组成分析ID")
    private Long id;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "分析字段")
    private String analysisField;

    @Schema(description = "分析维度")
    private String analysisDimension;

    @Schema(description = "图表类型")
    private String chartType;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "数据总数")
    private Integer totalCount;

    @Schema(description = "分组数量")
    private Integer groupCount;

    @Schema(description = "最大分组名称")
    private String maxGroup;

    @Schema(description = "最大分组占比(百分比)")
    private Double maxGroupPercentage;

    @Schema(description = "分组数据列表")
    private List<GroupDataItem> groupData;

    @Schema(description = "饼图数据")
    private List<Map<String, Object>> pieData;

    @Schema(description = "柱状图数据")
    private Map<String, Object> barData;

    @Schema(description = "占比分布")
    private Map<String, Double> distribution;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Data
    @Builder
    @Schema(description = "分组数据项")
    public static class GroupDataItem {
        private String name;
        private Integer value;
        private Double percentage;
        private String color;
    }
}