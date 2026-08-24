package org.flowengine.workflow.application.expression.dto;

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

    @Schema(description = "模板内容（兼容旧代码）")
    private String content;

    @Schema(description = "模板描述")
    private String description;

    /**
     * 兼容旧调用：expression -> template
     */
    public String getExpression() {
        return this.template;
    }

    /**
     * 兼容旧调用：expression -> template
     */
    public void setExpression(String expression) {
        this.template = expression;
    }
}
