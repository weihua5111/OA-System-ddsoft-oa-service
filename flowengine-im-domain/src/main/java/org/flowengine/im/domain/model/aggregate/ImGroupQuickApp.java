package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImGroupQuickApp - Group Quick Application Configuration Aggregate Root
 *
 * @author 陈伟华
 */
public class ImGroupQuickApp implements Serializable {

    private static final long serialVersionUID = 1L;

    private String quickAppId;
    private String groupId;
    private String appName;
    private String appIcon;
    private String appUrl;
    private String appType;
    private String appConfig;
    private Integer displayOrder;
    private Integer isEnabled;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public ImGroupQuickApp() {
    }

    public ImGroupQuickApp(String quickAppId, String groupId, String appName, String appIcon,
            String appUrl, String appType, String appConfig, Integer displayOrder,
            Integer isEnabled, String createBy, LocalDateTime createTime, String updateBy,
            LocalDateTime updateTime, Integer delFlag) {
        this.quickAppId = quickAppId;
        this.groupId = groupId;
        this.appName = appName;
        this.appIcon = appIcon;
        this.appUrl = appUrl;
        this.appType = appType;
        this.appConfig = appConfig;
        this.displayOrder = displayOrder;
        this.isEnabled = isEnabled;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    public String getQuickAppId() {
        return quickAppId;
    }

    public void setQuickAppId(String quickAppId) {
        this.quickAppId = quickAppId;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getAppName() {
        return appName;
    }

    public void setAppName(String appName) {
        this.appName = appName;
    }

    public String getAppIcon() {
        return appIcon;
    }

    public void setAppIcon(String appIcon) {
        this.appIcon = appIcon;
    }

    public String getAppUrl() {
        return appUrl;
    }

    public void setAppUrl(String appUrl) {
        this.appUrl = appUrl;
    }

    public String getAppType() {
        return appType;
    }

    public void setAppType(String appType) {
        this.appType = appType;
    }

    public String getAppConfig() {
        return appConfig;
    }

    public void setAppConfig(String appConfig) {
        this.appConfig = appConfig;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Integer getIsEnabled() {
        return isEnabled;
    }

    public void setIsEnabled(Integer isEnabled) {
        this.isEnabled = isEnabled;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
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
}
