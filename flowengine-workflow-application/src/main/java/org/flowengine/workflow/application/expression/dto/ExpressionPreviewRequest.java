package org.flowengine.workflow.application.expression.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 表达式预览请求
 */
@Data
@Schema(name = "ExpressionPreviewRequest", description = "表达式预览请求")
public class ExpressionPreviewRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表达式文本", required = true)
    private String expression;

    @Schema(description = "表单数据(键值对)")
    private Map<String, Object> formData;
}
