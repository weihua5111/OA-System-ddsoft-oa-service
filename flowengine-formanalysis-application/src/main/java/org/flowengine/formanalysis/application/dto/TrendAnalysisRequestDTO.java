package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 趋势分析请求 DTO
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析请求参数
 */
@Data
@Builder
@Schema(description = "趋势分析请求参数")
public class TrendAnalysisRequestDTO {

    @Schema(description = "趋势分析ID")
    private Long id;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "指标ID")
    private Integer indicatorId;

    @NotBlank(message = "时间维度不能为空")
    @Schema(description = "时间维度: day/week/month/quarter/year", required = true)
    private String timeDimension;

    @Schema(description = "分析维度: person/dept/form")
    private String analysisDimension;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "对比开始时间")
    private LocalDateTime compareStartTime;

    @Schema(description = "对比结束时间")
    private LocalDateTime compareEndTime;

    @Schema(description = "报表ID")
    private Integer reportId;

    @Schema(description = "页码")
    private Integer pageNo;

    @Schema(description = "每页数量")
    private Integer pageSize;
}