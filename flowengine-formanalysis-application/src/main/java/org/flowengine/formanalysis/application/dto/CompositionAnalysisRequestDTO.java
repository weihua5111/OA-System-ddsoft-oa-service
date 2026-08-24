package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组成分析请求 DTO
 * 
 * 20260417-陈伟华-表单分析模块：组成分析请求参数
 */
@Data
@Builder
@Schema(description = "组成分析请求参数")
public class CompositionAnalysisRequestDTO {

    @Schema(description = "组成分析ID")
    private Long id;

    @Schema(description = "表单ID")
    private Integer formId;

    @NotBlank(message = "分析字段不能为空")
    @Schema(description = "分析字段", required = true)
    private String analysisField;

    @Schema(description = "分析维度: form/dept/person/category")
    private String analysisDimension;

    @Schema(description = "图表类型: pie/bar/line/ring")
    private String chartType;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "筛选条件(JSON)")
    private String filterConditions;

    @Schema(description = "报表ID")
    private Integer reportId;

    @Schema(description = "最小占比(百分比)")
    private Double minPercentage;

    @Schema(description = "页码")
    private Integer pageNo;

    @Schema(description = "每页数量")
    private Integer pageSize;
}