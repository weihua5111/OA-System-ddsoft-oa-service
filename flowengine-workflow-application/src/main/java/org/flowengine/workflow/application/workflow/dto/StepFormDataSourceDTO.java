package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 步骤表单数据源DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "步骤表单数据源")
public class StepFormDataSourceDTO {
    @Schema(description = "数据源ID")
    private String dataSourceId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "流程ID")
    private String procId;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "数据源类型")
    private Integer sourceType;

    @Schema(description = "数据源值")
    private String sourceValue;

    @Schema(description = "数据源配置")
    private String sourceConfig;

    @Schema(description = "是否多选")
    private Integer multiple;

    @Schema(description = "是否必填")
    private Integer required;
}
