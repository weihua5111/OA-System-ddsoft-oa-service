package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量保存步骤定义请求DTO
 */
@Data
@Schema(name = "BatchStepDefinitionSaveRequest", description = "批量保存步骤定义请求")
public class BatchStepDefinitionSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤列表")
    private List<StepDefinitionSaveRequest> steps;
}
