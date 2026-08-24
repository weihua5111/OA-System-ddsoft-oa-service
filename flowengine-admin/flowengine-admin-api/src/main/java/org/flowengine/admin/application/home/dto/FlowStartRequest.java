package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 启动流程请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "启动流程请求DTO")
public class FlowStartRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "流程定义Key不能为空")
    @Schema(description = "流程定义Key", required = true)
    private String processDefinitionKey;

    @Schema(description = "业务关联ID")
    private String businessKey;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;

    @Schema(description = "备注")
    private String remark;
}
