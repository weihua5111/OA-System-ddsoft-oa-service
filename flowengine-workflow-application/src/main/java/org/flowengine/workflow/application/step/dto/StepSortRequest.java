package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 步骤排序请求DTO
 */
@Data
@Schema(name = "StepSortRequest", description = "步骤排序请求")
public class StepSortRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID列表(按排序顺序)")
    private List<String> stepIds;
}
