package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 流程定义创建DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程定义创建参数")
public class ProcessDefineCreateDTO {
    @Schema(description = "流程定义Key")
    @NotBlank(message = "流程定义Key不能为空")
    private String procDefKey;

    @Schema(description = "流程定义名称")
    @NotBlank(message = "流程定义名称不能为空")
    private String procDefName;

    @Schema(description = "流程分类ID")
    private String categoryId;

    @Schema(description = "流程描述")
    private String description;

    @Schema(description = "BPMN流程JSON")
    private String modelEditorJson;

    @Schema(description = "流程SVG图片")
    private String modelSvgXml;

    @Schema(description = "表单配置JSON")
    private String formJson;

    @Schema(description = "表单类型: custom-自定义表单, flowable-Flowable表单")
    private String formType;

    @Schema(description = "是否支持外部调用: Y-是, N-否")
    private String externalUse;

    @Schema(description = "备注")
    private String remark;
}
