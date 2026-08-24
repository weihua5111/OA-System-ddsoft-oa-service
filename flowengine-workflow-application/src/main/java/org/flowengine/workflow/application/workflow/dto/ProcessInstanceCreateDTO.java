package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 流程实例创建DTO（启动流程）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程实例创建参数（启动流程）")
public class ProcessInstanceCreateDTO {
    @Schema(description = "流程定义Key（可选，和procId二选一）")
    private String procKey;

    @Schema(description = "流程定义ID（兼容前端）")
    private String procId;

    @Schema(description = "流程实例标题")
    private String title;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "紧急程度: general-一般, urgent-紧急, very_urgent-非常紧急")
    private String urgency;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;
}
