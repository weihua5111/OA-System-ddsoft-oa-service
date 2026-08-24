package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单字段属性链接持久化对象
 * 对应 fe_wf_form_field_link 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_form_field_link")
public class FormFieldAttriLinkPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 链接ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long linkId;

    /** 流程定义ID */
    @TableField("definition_id")
    private String definitionId;

    /** 步骤ID */
    @TableField("step_id")
    private Long stepId;

    /** 流程实例ID */
    @TableField("proc_id")
    private String procId;

    /** 表单ID */
    @TableField("form_id")
    private String formId;

    /** 字段名称 */
    @TableField("field_name")
    private String fieldName;

    /** 字段标签 */
    @TableField("field_label")
    private String fieldLabel;

    /** 字段类型: TEXT, NUMBER, DATE, SELECT, RADIO, CHECKBOX, TEXTAREA, FILE, etc. */
    @TableField("field_type")
    private String fieldType;

    /** 属性名称: visible, editable, required, validation, etc. */
    @TableField("attribute_name")
    private String attributeName;

    /** 属性值 */
    @TableField("attribute_value")
    private String attributeValue;

    /** 链接类型: STATIC-静态, DYNAMIC-动态, EXPRESSION-表达式 */
    @TableField("link_type")
    private String linkType;

    /** 链接表达式 */
    @TableField("link_expression")
    private String linkExpression;

    /** 是否可见: 0-否, 1-是 */
    @TableField("is_visible")
    private Integer isVisible;

    /** 是否可编辑: 0-否, 1-是 */
    @TableField("is_editable")
    private Integer isEditable;

    /** 是否必填: 0-否, 1-是 */
    @TableField("is_required")
    private Integer isRequired;

    /** 验证规则 */
    @TableField("validation_rule")
    private String validationRule;

    /** 默认值 */
    @TableField("default_value")
    private String defaultValue;

    /** 占位符 */
    @TableField("placeholder")
    private String placeholder;

    /** 提示信息 */
    @TableField("tooltip")
    private String tooltip;

    /** 创建人 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
