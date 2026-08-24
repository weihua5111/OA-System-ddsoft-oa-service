package org.flowengine.domain.model.form.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 20260417-表单字段版本聚合根
 * 用于管理表单字段的历史版本
 * 
 * 注意：字段与 FormFieldVersionPO 保持一致
 */
public class FormFieldVersion {

    /** 版本ID */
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
    private String createBy;

    /** 创建人姓名 */
    private String createByName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private Integer delFlag;

    /** 备注 */
    private String remark;

    public FormFieldVersion() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFormId() {
        return formId;
    }

    public void setFormId(String formId) {
        this.formId = formId;
    }

    public String getFieldProp() {
        return fieldProp;
    }

    public void setFieldProp(String fieldProp) {
        this.fieldProp = fieldProp;
    }

    public Integer getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo) {
        this.versionNo = versionNo;
    }

    public String getVersionName() {
        return versionName;
    }

    public void setVersionName(String versionName) {
        this.versionName = versionName;
    }

    public String getVersionDesc() {
        return versionDesc;
    }

    public void setVersionDesc(String versionDesc) {
        this.versionDesc = versionDesc;
    }

    public String getFieldContent() {
        return fieldContent;
    }

    public void setFieldContent(String fieldContent) {
        this.fieldContent = fieldContent;
    }

    public Integer getContentLength() {
        return contentLength;
    }

    public void setContentLength(Integer contentLength) {
        this.contentLength = contentLength;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public String getCreateByName() {
        return createByName;
    }

    public void setCreateByName(String createByName) {
        this.createByName = createByName;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FormFieldVersion that = (FormFieldVersion) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "FormFieldVersion{" +
                "id='" + id + '\'' +
                ", formId='" + formId + '\'' +
                ", fieldProp='" + fieldProp + '\'' +
                ", versionNo=" + versionNo +
                ", versionName='" + versionName + '\'' +
                ", versionDesc='" + versionDesc + '\'' +
                ", fieldContent='" + fieldContent + '\'' +
                ", contentLength=" + contentLength +
                ", createBy='" + createBy + '\'' +
                ", createByName='" + createByName + '\'' +
                ", createTime=" + createTime +
                ", updateBy='" + updateBy + '\'' +
                ", updateTime=" + updateTime +
                ", delFlag=" + delFlag +
                ", remark='" + remark + '\'' +
                '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String id;
        private String formId;
        private String fieldProp;
        private Integer versionNo;
        private String versionName;
        private String versionDesc;
        private String fieldContent;
        private Integer contentLength;
        private String createBy;
        private String createByName;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;
        private Integer delFlag;
        private String remark;

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder formId(String formId) {
            this.formId = formId;
            return this;
        }

        public Builder fieldProp(String fieldProp) {
            this.fieldProp = fieldProp;
            return this;
        }

        public Builder versionNo(Integer versionNo) {
            this.versionNo = versionNo;
            return this;
        }

        public Builder versionName(String versionName) {
            this.versionName = versionName;
            return this;
        }

        public Builder versionDesc(String versionDesc) {
            this.versionDesc = versionDesc;
            return this;
        }

        public Builder fieldContent(String fieldContent) {
            this.fieldContent = fieldContent;
            return this;
        }

        public Builder contentLength(Integer contentLength) {
            this.contentLength = contentLength;
            return this;
        }

        public Builder createBy(String createBy) {
            this.createBy = createBy;
            return this;
        }

        public Builder createByName(String createByName) {
            this.createByName = createByName;
            return this;
        }

        public Builder createTime(LocalDateTime createTime) {
            this.createTime = createTime;
            return this;
        }

        public Builder updateBy(String updateBy) {
            this.updateBy = updateBy;
            return this;
        }

        public Builder updateTime(LocalDateTime updateTime) {
            this.updateTime = updateTime;
            return this;
        }

        public Builder delFlag(Integer delFlag) {
            this.delFlag = delFlag;
            return this;
        }

        public Builder remark(String remark) {
            this.remark = remark;
            return this;
        }

        public FormFieldVersion build() {
            FormFieldVersion version = new FormFieldVersion();
            version.setId(id);
            version.setFormId(formId);
            version.setFieldProp(fieldProp);
            version.setVersionNo(versionNo);
            version.setVersionName(versionName);
            version.setVersionDesc(versionDesc);
            version.setFieldContent(fieldContent);
            version.setContentLength(contentLength);
            version.setCreateBy(createBy);
            version.setCreateByName(createByName);
            version.setCreateTime(createTime);
            version.setUpdateBy(updateBy);
            version.setUpdateTime(updateTime);
            version.setDelFlag(delFlag);
            version.setRemark(remark);
            return version;
        }
    }
}
