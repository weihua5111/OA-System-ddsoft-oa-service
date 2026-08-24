package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 步骤操作配置保存请求DTO
 */
@Data
@Schema(name = "StepOperationConfigSaveRequest", description = "步骤操作配置保存请求")
public class StepOperationConfigSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "配置对象")
    private StepOperationConfigDTO config;
}
