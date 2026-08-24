package org.flowengine.workflow.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 表单编码DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "表单编码")
public class FormCodeDTO {

    @Schema(description = "表单编码")
    private String code;

    @Schema(description = "表单名称")
    private String name;
}
