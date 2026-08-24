package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * XML验证结果DTO
 */
@Data
@Schema(description = "XML验证结果")
public class XmlValidateResultDTO {

    @Schema(description = "是否有效")
    private Boolean valid;

    @Schema(description = "错误信息列表")
    private List<String> errors;
}