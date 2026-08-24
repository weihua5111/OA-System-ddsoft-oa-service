package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_app")
public class AppEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 应用信息 ====================
    /** 应用名称 */
    private String appName;

    /** 应用编码 */
    private String appCode;

    /** 应用类型:web-网页, app-原生应用, mini-小程序 */
    private String appType;

    /** 应用图标 */
    private String icon;

    /** 所属分类ID */
    private Long categoryId;

    /** 应用封面图片 */
    private String coverImage;

    /** 应用描述 */
    private String description;

    // ==================== 链接配置 ====================
    /** 应用URL */
    private String url;

    /** 路由路径 */
    private String routePath;

    /** 路由名称 */
    private String routeName;

    /** 组件路径 */
    private String componentPath;

    /** 路由参数(JSON) */
    private String routeParams;

    /** 外部链接URL */
    private String externalUrl;

    /** 打开方式:current-当前页, newWindow-新窗口, dialog-弹窗, fullscreen-全屏 */
    private String openType;

    // ==================== 状态配置 ====================
    /** 是否显示 */
    private String isShow;

    /** 状态:enabled-启用,disabled-禁用 */
    private String status;

    /** 安装状态:installed-已安装,uninstalled-未安装 */
    private String installStatus;

    /** 排序 */
    private Integer sort;

    /** 背景颜色 */
    private String backgroundColor;

    /** 文字颜色 */
    private String textColor;

    // ==================== 版本与权限 ====================
    /** 当前版本号 */
    private String version;

    /** 用户ID列表(JSON数组) */
    private String userIds;

    /** 部门ID列表(JSON数组) */
    private String deptIds;

    /** 角色ID列表(JSON数组) */
    private String roleIds;

    /** 应用权限标识 */
    private String permission;

    /** 应用配置JSON */
    private String appConfig;

    // ==================== 扩展配置 ====================
    /** 扩展字段1 */
    private String extend1;

    /** 扩展字段2 */
    private String extend2;

    /** 扩展字段3 */
    private String extend3;

    // ==================== 通用字段 ====================
    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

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

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String APP_TYPE_WEB = "web";
    public static final String APP_TYPE_APP = "app";
    public static final String APP_TYPE_MINI = "mini";

    public static final String OPEN_TYPE_CURRENT = "current";
    public static final String OPEN_TYPE_NEW_WINDOW = "newWindow";
    public static final String OPEN_TYPE_DIALOG = "dialog";
    public static final String OPEN_TYPE_FULLSCREEN = "fullscreen";

    public static final String SHOW = "1";
    public static final String HIDE = "0";

    public static final String STATUS_ENABLED = "enabled";
    public static final String STATUS_DISABLED = "disabled";

    public static final String INSTALL_STATUS_INSTALLED = "installed";
    public static final String INSTALL_STATUS_UNINSTALLED = "uninstalled";

    // ==================== 显式 getter/setter ====================
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }

    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }

    public String getAppType() { return appType; }
    public void setAppType(String appType) { this.appType = appType; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getRoutePath() { return routePath; }
    public void setRoutePath(String routePath) { this.routePath = routePath; }

    public String getRouteName() { return routeName; }
    public void setRouteName(String routeName) { this.routeName = routeName; }

    public String getComponentPath() { return componentPath; }
    public void setComponentPath(String componentPath) { this.componentPath = componentPath; }

    public String getRouteParams() { return routeParams; }
    public void setRouteParams(String routeParams) { this.routeParams = routeParams; }

    public String getExternalUrl() { return externalUrl; }
    public void setExternalUrl(String externalUrl) { this.externalUrl = externalUrl; }

    public String getOpenType() { return openType; }
    public void setOpenType(String openType) { this.openType = openType; }

    public String getIsShow() { return isShow; }
    public void setIsShow(String isShow) { this.isShow = isShow; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getInstallStatus() { return installStatus; }
    public void setInstallStatus(String installStatus) { this.installStatus = installStatus; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }

    public String getTextColor() { return textColor; }
    public void setTextColor(String textColor) { this.textColor = textColor; }

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }

    public String getUserIds() { return userIds; }
    public void setUserIds(String userIds) { this.userIds = userIds; }

    public String getDeptIds() { return deptIds; }
    public void setDeptIds(String deptIds) { this.deptIds = deptIds; }

    public String getRoleIds() { return roleIds; }
    public void setRoleIds(String roleIds) { this.roleIds = roleIds; }

    public String getPermission() { return permission; }
    public void setPermission(String permission) { this.permission = permission; }

    public String getAppConfig() { return appConfig; }
    public void setAppConfig(String appConfig) { this.appConfig = appConfig; }

    public String getExtend1() { return extend1; }
    public void setExtend1(String extend1) { this.extend1 = extend1; }

    public String getExtend2() { return extend2; }
    public void setExtend2(String extend2) { this.extend2 = extend2; }

    public String getExtend3() { return extend3; }
    public void setExtend3(String extend3) { this.extend3 = extend3; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}

