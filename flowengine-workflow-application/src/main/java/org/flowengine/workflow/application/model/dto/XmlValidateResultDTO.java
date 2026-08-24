package org.flowengine.workflow.application.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * XML校验结果DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "XML校验结果")
public class XmlValidateResultDTO {

    @Schema(description = "是否有效")
    private boolean valid;

    @Schema(description = "错误信息列表")
    private List<String> errors;
}
