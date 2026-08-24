package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 表单字段属性链接保存请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(name = "FormFieldAttriLinkSaveRequest", description = "表单字段属性链接保存请求")
public class FormFieldAttriLinkSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "步骤ID")
    private Long stepId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "字段属性链接列表")
    private List<FormFieldAttriLinkDTO> links;
}
