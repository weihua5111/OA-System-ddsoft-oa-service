package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 批量保存步骤定义请求
 */
@Data
@Schema(name = "BatchStepDefinitionSaveRequest", description = "批量保存步骤定义请求")
public class BatchStepDefinitionSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "步骤定义列表", required = true)
    private List<StepDefinitionSaveRequest> steps;
}
