package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单字段版本 PO（持久化对象）
 * 迁移自 jeespring-formdesign/FormFieldVersion.java
 */
@TableName("form_field_version")
public class FormFieldVersionPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 版本ID */
    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    /** 表单ID */
    private String formId;

    /** 字段属性名 */
    private String fieldProp;

    /** 版本号 */
    private Integer versionNo;

    /** 版本名称 */
    private String versionName;

    /** 版本说明 */
    private String versionDesc;

    /** 字段内容 */
    private String fieldContent;

    /** 内容长度 */
    private Integer contentLength;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建人姓名（关联查询） */
    private String createByName;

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
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFormId() { return formId; }
    public void setFormId(String formId) { this.formId = formId; }
    public String getFieldProp() { return fieldProp; }
    public void setFieldProp(String fieldProp) { this.fieldProp = fieldProp; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getVersionName() { return versionName; }
    public void setVersionName(String versionName) { this.versionName = versionName; }
    public String getVersionDesc() { return versionDesc; }
    public void setVersionDesc(String versionDesc) { this.versionDesc = versionDesc; }
    public String getFieldContent() { return fieldContent; }
    public void setFieldContent(String fieldContent) { this.fieldContent = fieldContent; }
    public Integer getContentLength() { return contentLength; }
    public void setContentLength(Integer contentLength) { this.contentLength = contentLength; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public String getCreateByName() { return createByName; }
    public void setCreateByName(String createByName) { this.createByName = createByName; }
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