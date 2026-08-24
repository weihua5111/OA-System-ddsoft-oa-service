package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 更新步骤排序请求
 */
@Data
@Schema(name = "UpdateStepSortRequest", description = "更新步骤排序请求")
public class UpdateStepSortRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "步骤ID列表(按新顺序排列)", required = true)
    private List<Long> stepIds;
}
