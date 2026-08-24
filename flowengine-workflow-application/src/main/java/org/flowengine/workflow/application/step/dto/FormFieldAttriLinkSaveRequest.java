package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 表单字段属性链接保存请求DTO
 */
@Data
@Schema(name = "FormFieldAttriLinkSaveRequest", description = "表单字段属性链接保存请求")
public class FormFieldAttriLinkSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private Long stepId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "链接列表")
    private List<FormFieldAttriLinkDTO> links;
}
