package org.flowengine.workflow.application.expression.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 表达式预览响应
 */
@Data
@Schema(name = "ExpressionPreviewResponse", description = "表达式预览响应")
public class ExpressionPreviewResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "是否成功")
    private Boolean success;

    @Schema(description = "预览结果")
    private String result;

    @Schema(description = "错误信息")
    private String errorMessage;

    @Schema(description = "变量解析详情")
    private Map<String, Object> variables;
}
