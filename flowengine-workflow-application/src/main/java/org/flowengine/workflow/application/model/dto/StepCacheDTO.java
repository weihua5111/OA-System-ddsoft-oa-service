package org.flowengine.workflow.application.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 流程步骤缓存 DTO
 */
@Data
@Schema(description = "流程步骤缓存")
public class StepCacheDTO {

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "步骤名称")
    private String stepName;

    @Schema(description = "步骤类型: startEvent/userTask/serviceTask/scriptTask/manualTask/endEvent")
    private String stepType;

    @Schema(description = "图标类型")
    private Integer iconType;
}
