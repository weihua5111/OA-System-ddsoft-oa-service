package org.flowengine.dynamic.domain.model.dynamic.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 动态字段聚合根
 * 负责管理动态表单字段的定义和验证规则
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class DynamicField {

    private String fieldId;
    private String formId;
    private String fieldCode;
    private String fieldName;
    private String fieldType;
    private Integer dataType;
    private Integer fieldLength;
    private Integer decimalLength;
    private String defaultValue;
    private String placeholder;
    private String validationRule;
    private Boolean required;
    private Boolean unique;
    private Boolean searchable;
    private Boolean sortable;
    private Integer showType;
    private String dictCode;
    private String optionsJson;
    private String formula;
    private Integer sortOrder;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public DynamicField() {
        this.required = false;
        this.unique = false;
        this.searchable = true;
        this.sortable = true;
        this.showType = 1;
        this.sortOrder = 0;
        this.delFlag = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建文本字段
     */
    public static DynamicField createTextField(String formId, String fieldCode, String fieldName,
                                                Integer fieldLength, Boolean required, Long createBy) {
        validateFieldCode(fieldCode);
        validateFieldName(fieldName);

        DynamicField field = new DynamicField();
        field.fieldId = java.util.UUID.randomUUID().toString().replace("-", "");
        field.formId = formId;
        field.fieldCode = fieldCode;
        field.fieldName = fieldName;
        field.fieldType = "text";
        field.dataType = 1;
        field.fieldLength = fieldLength != null ? fieldLength : 255;
        field.required = required != null ? required : false;
        field.createBy = createBy;
        field.createTime = LocalDateTime.now();
        field.updateTime = LocalDateTime.now();

        return field;
    }

    /**
     * 创建数字字段
     */
    public static DynamicField createNumberField(String formId, String fieldCode, String fieldName,
                                                   Integer fieldLength, Integer decimalLength,
                                                   Boolean required, Long createBy) {
        validateFieldCode(fieldCode);
        validateFieldName(fieldName);

        DynamicField field = new DynamicField();
        field.fieldId = java.util.UUID.randomUUID().toString().replace("-", "");
        field.formId = formId;
        field.fieldCode = fieldCode;
        field.fieldName = fieldName;
        field.fieldType = "number";
        field.dataType = 2;
        field.fieldLength = fieldLength != null ? fieldLength : 18;
        field.decimalLength = decimalLength != null ? decimalLength : 2;
        field.required = required != null ? required : false;
        field.createBy = createBy;
        field.createTime = LocalDateTime.now();
        field.updateTime = LocalDateTime.now();

        return field;
    }

    /**
     * 创建日期字段
     */
    public static DynamicField createDateField(String formId, String fieldCode, String fieldName,
                                                 Boolean required, Long createBy) {
        validateFieldCode(fieldCode);
        validateFieldName(fieldName);

        DynamicField field = new DynamicField();
        field.fieldId = java.util.UUID.randomUUID().toString().replace("-", "");
        field.formId = formId;
        field.fieldCode = fieldCode;
        field.fieldName = fieldName;
        field.fieldType = "date";
        field.dataType = 3;
        field.required = required != null ? required : false;
        field.createBy = createBy;
        field.createTime = LocalDateTime.now();
        field.updateTime = LocalDateTime.now();

        return field;
    }

    /**
     * 创建下拉选择字段
     */
    public static DynamicField createSelectField(String formId, String fieldCode, String fieldName,
                                                  String dictCode, String optionsJson,
                                                  Boolean required, Long createBy) {
        validateFieldCode(fieldCode);
        validateFieldName(fieldName);

        DynamicField field = new DynamicField();
        field.fieldId = java.util.UUID.randomUUID().toString().replace("-", "");
        field.formId = formId;
        field.fieldCode = fieldCode;
        field.fieldName = fieldName;
        field.fieldType = "select";
        field.dataType = 1;
        field.dictCode = dictCode;
        field.optionsJson = optionsJson;
        field.required = required != null ? required : false;
        field.createBy = createBy;
        field.createTime = LocalDateTime.now();
        field.updateTime = LocalDateTime.now();

        return field;
    }

    /**
     * 设置为必填
     */
    public void setRequired(Boolean required) {
        this.required = required != null ? required : false;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置为唯一
     */
    public void setUnique(Boolean unique) {
        this.unique = unique != null ? unique : false;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新验证规则
     */
    public void updateValidationRule(String validationRule) {
        this.validationRule = validationRule;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新选项
     */
    public void updateOptions(String optionsJson) {
        this.optionsJson = optionsJson;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新排序顺序
     */
    public void updateSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否文本类型
     */
    public boolean isTextType() {
        return "text".equals(this.fieldType) || "textarea".equals(this.fieldType);
    }

    /**
     * 是否数字类型
     */
    public boolean isNumberType() {
        return "number".equals(this.fieldType);
    }

    /**
     * 是否日期类型
     */
    public boolean isDateType() {
        return "date".equals(this.fieldType) || "datetime".equals(this.fieldType);
    }

    /**
     * 是否下拉类型
     */
    public boolean isSelectType() {
        return "select".equals(this.fieldType) || "radio".equals(this.fieldType) || "checkbox".equals(this.fieldType);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DynamicField that = (DynamicField) o;
        return Objects.equals(fieldId, that.fieldId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fieldId);
    }

    /**
     * 校验字段编码
     */
    private static void validateFieldCode(String fieldCode) {
        if (fieldCode == null || fieldCode.trim().isEmpty()) {
            throw new IllegalArgumentException("字段编码不能为空");
        }
        if (fieldCode.length() > 50) {
            throw new IllegalArgumentException("字段编码不能超过50个字符");
        }
        if (!fieldCode.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            throw new IllegalArgumentException("字段编码必须以字母开头，只能包含字母、数字和下划线");
        }
    }

    /**
     * 校验字段名称
     */
    private static void validateFieldName(String fieldName) {
        if (fieldName == null || fieldName.trim().isEmpty()) {
            throw new IllegalArgumentException("字段名称不能为空");
        }
        if (fieldName.length() > 50) {
            throw new IllegalArgumentException("字段名称不能超过50个字符");
        }
    }
}
