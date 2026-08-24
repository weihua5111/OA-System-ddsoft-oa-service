package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20260405-指标数据报表 VO
 */
@Data
@Schema(description = "指标数据报表返回对象")
public class IndicatorReportVO {

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "图表类型")
    private String chartType;

    @Schema(description = "X轴数据")
    private Object xAxisData;

    @Schema(description = "系列数据")
    private Object seriesData;

    @Schema(description = "汇总数据")
    private Object summaryData;

    @Schema(description = "是否关注")
    private Boolean ifFollowWithInterest;
}