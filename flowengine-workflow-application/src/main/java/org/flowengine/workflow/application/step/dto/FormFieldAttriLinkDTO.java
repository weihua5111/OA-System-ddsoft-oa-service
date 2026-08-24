package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 表单字段属性链接DTO
 */
@Data
@Schema(name = "FormFieldAttriLinkDTO", description = "表单字段属性链接DTO")
public class FormFieldAttriLinkDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "链接ID")
    private Long linkId;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private Long stepId;

    @Schema(description = "流程ID")
    private String procId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "字段名称")
    private String fieldName;

    @Schema(description = "字段标签")
    private String fieldLabel;

    @Schema(description = "字段类型")
    private String fieldType;

    @Schema(description = "属性名称")
    private String attributeName;

    @Schema(description = "属性值")
    private String attributeValue;

    @Schema(description = "链接类型")
    private String linkType;

    @Schema(description = "链接表达式")
    private String linkExpression;

    @Schema(description = "是否可见")
    private Boolean visible;

    @Schema(description = "是否可编辑")
    private Boolean editable;

    @Schema(description = "是否必填")
    private Boolean required;

    @Schema(description = "校验规则")
    private String validationRule;

    @Schema(description = "默认值")
    private String defaultValue;

    @Schema(description = "占位提示")
    private String placeholder;

    @Schema(description = "提示信息")
    private String tooltip;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private java.time.LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private java.time.LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "源字段ID")
    private String sourceFieldId;

    @Schema(description = "目标字段ID")
    private String targetFieldId;

    @Schema(description = "属性映射")
    private Map<String, String> attributeMapping;
}
