package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 流程模型详情DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "流程模型详情")
public class ModelDetailDTO extends ModelListDTO {

    @Schema(description = "版本历史列表")
    private List<ModelVersionDTO> versions;
}
