package org.flowengine.workflow.application.expression.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 表达式变量DTO
 */
@Data
@Schema(name = "ExpressionVariableDTO", description = "表达式变量DTO")
public class ExpressionVariableDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "变量编码")
    private String code;

    @Schema(description = "变量名称")
    private String name;

    @Schema(description = "变量描述")
    private String description;

    @Schema(description = "示例")
    private String example;

    @Schema(description = "变量类型: STRING, NUMBER, DATETIME, BOOLEAN")
    private String type;

    @Schema(description = "变量分类")
    private String category;
}