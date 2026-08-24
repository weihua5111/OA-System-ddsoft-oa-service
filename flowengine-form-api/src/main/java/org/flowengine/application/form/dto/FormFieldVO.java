package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260706-陈伟华-表单字段视图对象
 * <p>
 * 用于在 {@code /admin/formDesign/getFormFields} 接口中向前端返回表单设计器里定义的所有字段。
 * 该 VO 字段命名与前端 {@code FormManagementPanel.vue} 中
 * {@code normalizeFormField()} 期待的字段一一对应（fieldId/fieldName/fieldType/parentId/...），
 * 以便前端无需再二次包装即可直接渲染"组件属性设置"表格。
 * </p>
 *
 * @author 陈伟华
 */
@Schema(description = "表单字段")
public class FormFieldVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 字段 ID（对应表单设计器中的 prop） */
    @Schema(description = "字段ID")
    private String fieldId;

    /** 字段名称（对应表单设计器中的 label） */
    @Schema(description = "字段名称")
    private String fieldName;

    /** 字段类型（input/select/textarea/...） */
    @Schema(description = "字段类型")
    private String fieldType;

    /** 父字段 ID（dynamic 子字段场景） */
    @Schema(description = "父字段ID")
    private String parentId;

    /** 是否只读 */
    @Schema(description = "是否只读")
    private Boolean readonly;

    /** 是否显示 */
    @Schema(description = "是否显示")
    private Boolean display;

    /** 是否必填 */
    @Schema(description = "是否必填")
    private Boolean required;

    public FormFieldVO() {}

    public FormFieldVO(String fieldId, String fieldName, String fieldType,
                       String parentId, Boolean readonly, Boolean display, Boolean required) {
        this.fieldId = fieldId;
        this.fieldName = fieldName;
        this.fieldType = fieldType;
        this.parentId = parentId;
        this.readonly = readonly;
        this.display = display;
        this.required = required;
    }

    public String getFieldId() { return fieldId; }
    public void setFieldId(String fieldId) { this.fieldId = fieldId; }

    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }

    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }

    public Boolean getReadonly() { return readonly; }
    public void setReadonly(Boolean readonly) { this.readonly = readonly; }

    public Boolean getDisplay() { return display; }
    public void setDisplay(Boolean display) { this.display = display; }

    public Boolean getRequired() { return required; }
    public void setRequired(Boolean required) { this.required = required; }
}