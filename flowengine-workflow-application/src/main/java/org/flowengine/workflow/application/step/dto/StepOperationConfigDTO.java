package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 步骤操作配置DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "StepOperationConfigDTO", description = "步骤操作配置DTO")
public class StepOperationConfigDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "亮灯预警配置")
    private List<LightWarningItemDTO> lightWarningConfig;

    @Schema(description = "选人步骤配置")
    private List<SelectStepItemDTO> selectStepConfig;

    @Schema(description = "看板配置")
    private KanbanConfigDTO kanbanConfig;

    @Schema(description = "拼接业务配置")
    private List<SplicingItemDTO> splicingConfig;

    @Schema(description = "按钮配置")
    private List<ButtonConfigItemDTO> buttonConfig;

    @Schema(description = "条件配置")
    private List<ConditionConfigItemDTO> conditionConfig;
}