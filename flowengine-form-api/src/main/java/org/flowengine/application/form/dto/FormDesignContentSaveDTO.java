package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260328-陈伟华-表单设计内容保存 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "表单设计内容保存")
public class FormDesignContentSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单版本号（为空时默认为1）")
    private Integer formVersion;

    @Schema(description = "表单内容（JSON格式）")
    private String formContent;

    public FormDesignContentSaveDTO() {}

    public Integer getFormId() { return formId; }
    public void setFormId(Integer formId) { this.formId = formId; }

    public Integer getFormVersion() { return formVersion; }
    public void setFormVersion(Integer formVersion) { this.formVersion = formVersion; }

    public String getFormContent() { return formContent; }
    public void setFormContent(String formContent) { this.formContent = formContent; }
}