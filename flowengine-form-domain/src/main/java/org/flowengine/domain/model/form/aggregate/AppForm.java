package org.flowengine.domain.model.form.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 20260402-应用表单聚合根
 * 迁移自 jeespring-app/App.java
 * 
 * 应用表单实体，包含应用的基本信息、配置、关联表单等功能
 */
public class AppForm {

    /** 应用ID */
    private String id;

    /** 唯一标识 */
    private String uuid;

    /** 应用名称 */
    private String appName;

    /** 应用分类ID */
    private String appGroup;

    /** 应用分类名称 */
    private String appGroupName;

    /** 应用图标 */
    private String appIcon;

    /** 应用图标颜色 */
    private String appIconColor;

    /** 显示状态：0-隐藏，1-显示 */
    private Integer appShowStatus;

    /** 排序号 */
    private Integer sortNo;

    /** 关联表单ID */
    private String tableFormId;

    /** 关联表单名称 */
    private String tableFormName;

    /** 业务流程ID */
    private String busFlowId;

    /** 业务流程名称 */
    private String busFlowName;

    /** 业务流程步骤ID */
    private String busFlowStepId;

    /** 业务流程步骤名称 */
    private String busFlowStepName;

    /** 应用描述 */
    private String description;

    /** 是否启用：0-禁用，1-启用 */
    private Integer status;

    /** 创建用户ID */
    private String createUserId;

    /** 创建用户名称 */
    private String createUserName;

    /** 创建用户部门ID */
    private String createDeptId;

    /** 创建用户部门名称 */
    private String createDeptName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新用户ID */
    private String updateUserId;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;

    public AppForm() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getAppName() {
        return appName;
    }

    public void setAppName(String appName) {
        this.appName = appName;
    }

    public String getAppGroup() {
        return appGroup;
    }

    public void setAppGroup(String appGroup) {
        this.appGroup = appGroup;
    }

    public String getAppGroupName() {
        return appGroupName;
    }

    public void setAppGroupName(String appGroupName) {
        this.appGroupName = appGroupName;
    }

    public String getAppIcon() {
        return appIcon;
    }

    public void setAppIcon(String appIcon) {
        this.appIcon = appIcon;
    }

    public String getAppIconColor() {
        return appIconColor;
    }

    public void setAppIconColor(String appIconColor) {
        this.appIconColor = appIconColor;
    }

    public Integer getAppShowStatus() {
        return appShowStatus;
    }

    public void setAppShowStatus(Integer appShowStatus) {
        this.appShowStatus = appShowStatus;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public String getTableFormId() {
        return tableFormId;
    }

    public void setTableFormId(String tableFormId) {
        this.tableFormId = tableFormId;
    }

    public String getTableFormName() {
        return tableFormName;
    }

    public void setTableFormName(String tableFormName) {
        this.tableFormName = tableFormName;
    }

    public String getBusFlowId() {
        return busFlowId;
    }

    public void setBusFlowId(String busFlowId) {
        this.busFlowId = busFlowId;
    }

    public String getBusFlowName() {
        return busFlowName;
    }

    public void setBusFlowName(String busFlowName) {
        this.busFlowName = busFlowName;
    }

    public String getBusFlowStepId() {
        return busFlowStepId;
    }

    public void setBusFlowStepId(String busFlowStepId) {
        this.busFlowStepId = busFlowStepId;
    }

    public String getBusFlowStepName() {
        return busFlowStepName;
    }

    public void setBusFlowStepName(String busFlowStepName) {
        this.busFlowStepName = busFlowStepName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getCreateUserId() {
        return createUserId;
    }

    public void setCreateUserId(String createUserId) {
        this.createUserId = createUserId;
    }

    public String getCreateUserName() {
        return createUserName;
    }

    public void setCreateUserName(String createUserName) {
        this.createUserName = createUserName;
    }

    public String getCreateDeptId() {
        return createDeptId;
    }

    public void setCreateDeptId(String createDeptId) {
        this.createDeptId = createDeptId;
    }

    public String getCreateDeptName() {
        return createDeptName;
    }

    public void setCreateDeptName(String createDeptName) {
        this.createDeptName = createDeptName;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateUserId() {
        return updateUserId;
    }

    public void setUpdateUserId(String updateUserId) {
        this.updateUserId = updateUserId;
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

    /**
     * 20260402-创建新的应用
     */
    public static AppForm create(String appName, String appGroup) {
        return AppForm.builder()
                .appName(appName)
                .appGroup(appGroup)
                .appShowStatus(1)
                .status(1)
                .delFlag(0)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-创建新的应用（带关联表单）
     */
    public static AppForm create(String appName, String appGroup, String tableFormId, String creator) {
        return AppForm.builder()
                .appName(appName)
                .appGroup(appGroup)
                .tableFormId(tableFormId)
                .createUserId(creator)
                .appShowStatus(1)
                .status(1)
                .delFlag(0)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260402-检查是否显示
     */
    public boolean isVisible() {
        return appShowStatus != null && appShowStatus == 1;
    }

    /**
     * 20260402-检查是否启用
     */
    public boolean isEnabled() {
        return status != null && status == 1;
    }

    /**
     * 20260402-标记删除
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-更新显示状态
     */
    public void updateShowStatus(Integer showStatus) {
        this.appShowStatus = showStatus;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-更新排序号
     */
    public void updateSortNo(Integer sortNo) {
        this.sortNo = sortNo;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-更新业务流程
     */
    public void updateBusFlow(String busFlowId, String busFlowName, String busFlowStepId) {
        this.busFlowId = busFlowId;
        this.busFlowName = busFlowName;
        this.busFlowStepId = busFlowStepId;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-显示应用
     */
    public void show() {
        this.appShowStatus = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260402-隐藏应用
     */
    public void hide() {
        this.appShowStatus = 0;
        this.updateTime = LocalDateTime.now();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AppForm appForm = (AppForm) o;
        return Objects.equals(id, appForm.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "AppForm{" +
                "id='" + id + '\'' +
                ", uuid='" + uuid + '\'' +
                ", appName='" + appName + '\'' +
                ", appGroup='" + appGroup + '\'' +
                ", appGroupName='" + appGroupName + '\'' +
                ", appIcon='" + appIcon + '\'' +
                ", appIconColor='" + appIconColor + '\'' +
                ", appShowStatus=" + appShowStatus +
                ", sortNo=" + sortNo +
                ", tableFormId='" + tableFormId + '\'' +
                ", tableFormName='" + tableFormName + '\'' +
                ", busFlowId='" + busFlowId + '\'' +
                ", busFlowName='" + busFlowName + '\'' +
                ", busFlowStepId='" + busFlowStepId + '\'' +
                ", busFlowStepName='" + busFlowStepName + '\'' +
                ", description='" + description + '\'' +
                ", status=" + status +
                ", createUserId='" + createUserId + '\'' +
                ", createUserName='" + createUserName + '\'' +
                ", createDeptId='" + createDeptId + '\'' +
                ", createDeptName='" + createDeptName + '\'' +
                ", createTime=" + createTime +
                ", updateUserId='" + updateUserId + '\'' +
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
        private String uuid;
        private String appName;
        private String appGroup;
        private String appGroupName;
        private String appIcon;
        private String appIconColor;
        private Integer appShowStatus;
        private Integer sortNo;
        private String tableFormId;
        private String tableFormName;
        private String busFlowId;
        private String busFlowName;
        private String busFlowStepId;
        private String busFlowStepName;
        private String description;
        private Integer status;
        private String createUserId;
        private String createUserName;
        private String createDeptId;
        private String createDeptName;
        private LocalDateTime createTime;
        private String updateUserId;
        private LocalDateTime updateTime;
        private Integer delFlag;
        private String remark;

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder uuid(String uuid) {
            this.uuid = uuid;
            return this;
        }

        public Builder appName(String appName) {
            this.appName = appName;
            return this;
        }

        public Builder appGroup(String appGroup) {
            this.appGroup = appGroup;
            return this;
        }

        public Builder appGroupName(String appGroupName) {
            this.appGroupName = appGroupName;
            return this;
        }

        public Builder appIcon(String appIcon) {
            this.appIcon = appIcon;
            return this;
        }

        public Builder appIconColor(String appIconColor) {
            this.appIconColor = appIconColor;
            return this;
        }

        public Builder appShowStatus(Integer appShowStatus) {
            this.appShowStatus = appShowStatus;
            return this;
        }

        public Builder sortNo(Integer sortNo) {
            this.sortNo = sortNo;
            return this;
        }

        public Builder tableFormId(String tableFormId) {
            this.tableFormId = tableFormId;
            return this;
        }

        public Builder tableFormName(String tableFormName) {
            this.tableFormName = tableFormName;
            return this;
        }

        public Builder busFlowId(String busFlowId) {
            this.busFlowId = busFlowId;
            return this;
        }

        public Builder busFlowName(String busFlowName) {
            this.busFlowName = busFlowName;
            return this;
        }

        public Builder busFlowStepId(String busFlowStepId) {
            this.busFlowStepId = busFlowStepId;
            return this;
        }

        public Builder busFlowStepName(String busFlowStepName) {
            this.busFlowStepName = busFlowStepName;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder status(Integer status) {
            this.status = status;
            return this;
        }

        public Builder createUserId(String createUserId) {
            this.createUserId = createUserId;
            return this;
        }

        public Builder createUserName(String createUserName) {
            this.createUserName = createUserName;
            return this;
        }

        public Builder createDeptId(String createDeptId) {
            this.createDeptId = createDeptId;
            return this;
        }

        public Builder createDeptName(String createDeptName) {
            this.createDeptName = createDeptName;
            return this;
        }

        public Builder createTime(LocalDateTime createTime) {
            this.createTime = createTime;
            return this;
        }

        public Builder updateUserId(String updateUserId) {
            this.updateUserId = updateUserId;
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

        public AppForm build() {
            AppForm appForm = new AppForm();
            appForm.setId(id);
            appForm.setUuid(uuid);
            appForm.setAppName(appName);
            appForm.setAppGroup(appGroup);
            appForm.setAppGroupName(appGroupName);
            appForm.setAppIcon(appIcon);
            appForm.setAppIconColor(appIconColor);
            appForm.setAppShowStatus(appShowStatus);
            appForm.setSortNo(sortNo);
            appForm.setTableFormId(tableFormId);
            appForm.setTableFormName(tableFormName);
            appForm.setBusFlowId(busFlowId);
            appForm.setBusFlowName(busFlowName);
            appForm.setBusFlowStepId(busFlowStepId);
            appForm.setBusFlowStepName(busFlowStepName);
            appForm.setDescription(description);
            appForm.setStatus(status);
            appForm.setCreateUserId(createUserId);
            appForm.setCreateUserName(createUserName);
            appForm.setCreateDeptId(createDeptId);
            appForm.setCreateDeptName(createDeptName);
            appForm.setCreateTime(createTime);
            appForm.setUpdateUserId(updateUserId);
            appForm.setUpdateTime(updateTime);
            appForm.setDelFlag(delFlag);
            appForm.setRemark(remark);
            return appForm;
        }
    }
}
