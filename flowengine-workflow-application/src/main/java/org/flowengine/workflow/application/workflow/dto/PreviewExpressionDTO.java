package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 表达式预览数据传输对象
 */
@Data
@Schema(name = "PreviewExpressionDTO", description = "表达式预览数据传输对象")
public class PreviewExpressionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表达式文本")
    private String expressionText;

    @Schema(description = "变量值映射")
    private Map<String, String> variables;
}
