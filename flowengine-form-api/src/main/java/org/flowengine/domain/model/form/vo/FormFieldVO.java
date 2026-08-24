package org.flowengine.domain.model.form.vo;

/**
 * 20260328-陈伟华-表单字段信息值对象
 * 迁移自 jeespring-formdesign/FormFieldVo.java
 */
public record FormFieldVO(
    /** 字段ID */
    String id,
    /** 字段属性名 */
    String prop,
    /** 字段标签 */
    String label,
    /** 字段类型 */
    String type,
    /** 字段值 */
    Object value,
    /** 是否必填 */
    Boolean required,
    /** 字段宽度 */
    Integer width,
    /** 占位文本 */
    String placeholder
) {
}
