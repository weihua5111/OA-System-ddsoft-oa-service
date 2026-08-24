package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单字段属性链接DTO
 *
 * @author ChenWeihua
 * @since JDK 25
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

    @Schema(description = "流程实例ID")
    private String procId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "字段名称")
    private String fieldName;

    @Schema(description = "字段标签")
    private String fieldLabel;

    @Schema(description = "字段类型: TEXT, NUMBER, DATE, SELECT, RADIO, CHECKBOX, TEXTAREA, FILE, etc.")
    private String fieldType;

    @Schema(description = "属性名称: visible, editable, required, validation, etc.")
    private String attributeName;

    @Schema(description = "属性值")
    private String attributeValue;

    @Schema(description = "链接类型: STATIC-静态, DYNAMIC-动态, EXPRESSION-表达式")
    private String linkType;

    @Schema(description = "链接表达式")
    private String linkExpression;

    @Schema(description = "是否可见: 0-否, 1-是")
    private Integer isVisible;

    @Schema(description = "是否可编辑: 0-否, 1-是")
    private Integer isEditable;

    @Schema(description = "是否必填: 0-否, 1-是")
    private Integer isRequired;

    @Schema(description = "校验规则")
    private String validationRule;

    @Schema(description = "默认值")
    private String defaultValue;

    @Schema(description = "占位符")
    private String placeholder;

    @Schema(description = "提示信息")
    private String tooltip;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;
}
