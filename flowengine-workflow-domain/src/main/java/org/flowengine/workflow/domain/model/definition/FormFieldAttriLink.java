package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表单字段属性链接领域模型（对应 fe_wf_form_field_link 表）
 * <p>
 * 字段与 {@code FormFieldAttriLinkPO} 逐字同名、顺序一致：一对一无增减，
 * 避免 PO↔领域模型互转时静默漏字段。
 * <p>
 * 注意：本表主键是 {@code linkId}（没有 {@code id} 字段），端口方法命名需据此区分。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormFieldAttriLink {

    /** 链接ID（本表主键） */
    private Long linkId;

    /** 流程定义ID */
    private String definitionId;

    /** 步骤ID */
    private Long stepId;

    /** 流程实例ID */
    private String procId;

    /** 表单ID */
    private String formId;

    /** 字段名称 */
    private String fieldName;

    /** 字段标签 */
    private String fieldLabel;

    /** 字段类型: TEXT, NUMBER, DATE, SELECT, RADIO, CHECKBOX, TEXTAREA, FILE, etc. */
    private String fieldType;

    /** 属性名称: visible, editable, required, validation, etc. */
    private String attributeName;

    /** 属性值 */
    private String attributeValue;

    /** 链接类型: STATIC-静态, DYNAMIC-动态, EXPRESSION-表达式 */
    private String linkType;

    /** 链接表达式 */
    private String linkExpression;

    /** 是否可见: 0-否, 1-是 */
    private Integer isVisible;

    /** 是否可编辑: 0-否, 1-是 */
    private Integer isEditable;

    /** 是否必填: 0-否, 1-是 */
    private Integer isRequired;

    /** 验证规则 */
    private String validationRule;

    /** 默认值 */
    private String defaultValue;

    /** 占位符 */
    private String placeholder;

    /** 提示信息 */
    private String tooltip;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
