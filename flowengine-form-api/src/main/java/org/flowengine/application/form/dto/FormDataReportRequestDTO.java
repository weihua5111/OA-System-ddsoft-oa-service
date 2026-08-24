package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 20260402-表单数据报表请求 DTO
 */
@Builder
@Data
@Schema(description = "表单数据报表请求参数")
public class FormDataReportRequestDTO {

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "责任人")
    private String personResponsible;

    @Schema(description = "分类ID")
    private String formGroupId;

    @Schema(description = "负责部门")
    private String responsibleDepartment;

    @Schema(description = "风险预警")
    private String riskWarning;

    @Schema(description = "类型")
    private Integer type;

    @Schema(description = "页码")
    private Integer pageNo;

    @Schema(description = "每页数量")
    private Integer pageSize;
}