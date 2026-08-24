package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 20260605-组成分析数据 VO
 * 用于图表展示，饼图/柱状图数据
 */
@Builder
@Data
@Schema(description = "组成分析数据")
public class CompositionAnalysisVO {

    @Schema(description = "字段名称")
    private String fieldName;

    @Schema(description = "列名/值")
    private String columnName;

    @Schema(description = "数量")
    private Integer num;

    @Schema(description = "单位")
    private String unit;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "提示文本")
    private String prompt;

    @Schema(description = "时间")
    private String columnTime;
}
