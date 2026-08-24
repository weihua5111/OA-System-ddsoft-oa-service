package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 20260405-指标汇总数据 VO
 */
@Builder
@Data
@Schema(description = "指标汇总数据返回对象")
public class IndicatorOverviewVO {

    @Schema(description = "指标总数")
    private Integer totalCount;

    @Schema(description = "正常数量")
    private Integer normalCount;

    @Schema(description = "预警数量")
    private Integer warningCount;

    @Schema(description = "关注数量")
    private Integer followCount;

    @Schema(description = "趋势数据")
    private Object trendData;
}