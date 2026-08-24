package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 表达式模板DTO
 */
@Data
@Schema(name = "ExpressionTemplateDTO", description = "表达式模板DTO")
public class ExpressionTemplateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "模板编码")
    private String code;

    @Schema(description = "模板名称")
    private String name;

    @Schema(description = "模板表达式")
    private String template;

    @Schema(description = "模板描述")
    private String description;
}
