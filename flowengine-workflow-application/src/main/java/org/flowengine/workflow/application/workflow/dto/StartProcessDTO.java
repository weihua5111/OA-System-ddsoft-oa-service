package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 启动流程DTO
 */
@Data
@Schema(description = "启动流程")
public class StartProcessDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "流程Key不能为空")
    @Schema(description = "流程Key")
    private String procKey;

    @Schema(description = "业务键")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "紧急程度")
    private String urgency;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;
}