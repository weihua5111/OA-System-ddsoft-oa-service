package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单设计内容 PO（持久化对象）
 * 迁移自 jeespring-formdesign/FormDesignContent.java
 */
@TableName(value = "form_design_content", autoResultMap = true)
public class FormDesignContentPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 内容ID */
    @TableId(value = "content_id", type = IdType.AUTO)
    private Integer contentId;

    /** 表单ID */
    private Integer formId;

    /** 表单版本号 */
    private Integer formVersion;

    /** 表单内容（JSON格式） */
    private String formContent;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;

    // 显式 getter/setter（解决 Lombok 在 JDK25 下可能的兼容性问题）
    public Integer getContentId() { return contentId; }
    public void setContentId(Integer contentId) { this.contentId = contentId; }
    public Integer getFormId() { return formId; }
    public void setFormId(Integer formId) { this.formId = formId; }
    public Integer getFormVersion() { return formVersion; }
    public void setFormVersion(Integer formVersion) { this.formVersion = formVersion; }
    public String getFormContent() { return formContent; }
    public void setFormContent(String formContent) { this.formContent = formContent; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}