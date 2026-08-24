package org.flowengine.form.application.formdata;

import lombok.Data;

import java.util.List;

/**
 * 20260723-表单字段 Schema（从 form_design.form_content 或 fe_wf_model.form_json 解析得到）
 *
 * 一个字段 = 一个 {@link FieldSchema}
 * 一次保存 = 一份 {@link FormSchema}
 *
 * @author 陈伟华
 */
@Data
public class FormSchema {

    /** 表单 id（form_design.form_id，可空） */
    private Integer formId;

    /** 表单 key（拼音短码） */
    private String formKey;

    /** 表单版本（int） */
    private Integer formVersion;

    /** 表单中文名（用于 COMMENT） */
    private String formName;

    /** 字段列表 */
    private List<FieldSchema> fields;

    /**
     * 字段定义
     */
    @Data
    public static class FieldSchema {
        /** 前端字段名（rule[].field） */
        private String fieldName;

        /** 前端字段中文标题（rule[].title） */
        private String title;

        /** 前端组件类型（input/select/...） */
        private String widgetType;

        /** PG 数据类型（VARCHAR/TEXT/BIGINT/NUMERIC/DATE/TIMESTAMP/JSONB/SMALLINT） */
        private String dbType;

        /** VARCHAR 长度（默认 255） */
        private Integer dbLength;

        /** NUMERIC 小数位（默认 0） */
        private Integer dbDecimal;

        /** 1=可空, 0=非空（rule[].$required → nullable） */
        private Integer nullable;

        /** 默认值 */
        private String defaultValue;

        /** 排序 */
        private Integer ordinal;
    }
}