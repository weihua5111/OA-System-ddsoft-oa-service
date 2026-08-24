package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 预览表达式请求DTO
 */
@Data
@Schema(name = "PreviewExpressionRequest", description = "预览表达式请求")
public class PreviewExpressionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表达式")
    private String expression;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;
}
