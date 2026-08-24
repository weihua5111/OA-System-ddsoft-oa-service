package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 流程模型版本历史DTO
 */
@Data
@Schema(description = "流程模型版本历史")
public class ModelVersionsDTO {

    @Schema(description = "当前版本号")
    private Integer currentVersion;

    @Schema(description = "版本列表")
    private List<ModelVersionDTO> versions;
}