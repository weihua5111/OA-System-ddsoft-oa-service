package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.flowengine.admin.domain.model.business.entity.AppEntity;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用保存DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "应用保存DTO")
public class AppSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "应用ID用于更新", example = "1")
    private Long id;

    @NotBlank(message = "应用名称不能为空")
    @Size(min = 1, max = 100, message = "应用名称长度必须在1-100之间")
    @Schema(description = "应用名称", example = "审批中心")
    private String appName;

    @NotBlank(message = "应用编码不能为空")
    @Size(min = 1, max = 50, message = "应用编码长度必须在1-50之间")
    @Schema(description = "应用编码", example = "approval_center")
    private String appCode;

    @Schema(description = "应用类型:web-网页, app-原生应用, mini-小程序")
    private String appType;

    @Schema(description = "所属分类ID")
    private Long categoryId;

    @Schema(description = "应用图标")
    private String icon;

    @Schema(description = "应用封面图片")
    private String coverImage;

    @Schema(description = "应用描述")
    private String description;

    @Schema(description = "应用URL")
    private String url;

    @Schema(description = "路由路径")
    private String routePath;

    @Schema(description = "路由名称")
    private String routeName;

    @Schema(description = "组件路径")
    private String componentPath;

    @Schema(description = "路由参数(JSON)")
    private String routeParams;

    @Schema(description = "外部链接URL")
    private String externalUrl;

    @Schema(description = "打开方式:current-当前页, newWindow-新窗口, dialog-弹窗, fullscreen-全屏")
    private String openType;

    @Schema(description = "是否显示")
    private String isShow;

    @Schema(description = "排序值")
    private Integer sort;

    @Schema(description = "背景颜色")
    private String backgroundColor;

    @Schema(description = "文字颜色")
    private String textColor;

    @Schema(description = "状态:enabled-启用,disabled-禁用")
    private String status;

    @Schema(description = "安装状态:installed-已安装,uninstalled-未安装")
    private String installStatus;

    @Schema(description = "当前版本号")
    private String version;

    @Schema(description = "用户ID列表(JSON数组)")
    private String userIds;

    @Schema(description = "部门ID列表(JSON数组)")
    private String deptIds;

    @Schema(description = "角色ID列表(JSON数组)")
    private String roleIds;

    @Schema(description = "应用权限标识")
    private String permission;

    @Schema(description = "应用配置JSON")
    private String appConfig;

    @Schema(description = "扩展字段1")
    private String extend1;

    @Schema(description = "扩展字段2")
    private String extend2;

    @Schema(description = "扩展字段3")
    private String extend3;

    @Schema(description = "备注信息")
    private String remark;

    public AppSaveDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }

    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }

    public String getAppType() { return appType; }
    public void setAppType(String appType) { this.appType = appType; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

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

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }

    public String getTextColor() { return textColor; }
    public void setTextColor(String textColor) { this.textColor = textColor; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getInstallStatus() { return installStatus; }
    public void setInstallStatus(String installStatus) { this.installStatus = installStatus; }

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

    /**
     * 转换为应用实体
     */
    public AppEntity toEntity() {
        AppEntity entity = new AppEntity();
        entity.setId(this.id);
        entity.setAppName(this.appName);
        entity.setAppCode(this.appCode);
        entity.setAppType(this.appType != null ? this.appType : AppEntity.APP_TYPE_WEB);
        entity.setCategoryId(this.categoryId);
        entity.setIcon(this.icon);
        entity.setCoverImage(this.coverImage);
        entity.setDescription(this.description);
        entity.setUrl(this.url);
        entity.setRoutePath(this.routePath);
        entity.setRouteName(this.routeName);
        entity.setComponentPath(this.componentPath);
        entity.setRouteParams(this.routeParams);
        entity.setExternalUrl(this.externalUrl);
        entity.setOpenType(this.openType != null ? this.openType : AppEntity.OPEN_TYPE_CURRENT);
        entity.setIsShow(this.isShow != null ? this.isShow : AppEntity.SHOW);
        entity.setSort(this.sort != null ? this.sort : 0);
        entity.setBackgroundColor(this.backgroundColor);
        entity.setTextColor(this.textColor);
        entity.setStatus(this.status != null ? this.status : AppEntity.STATUS_DISABLED);
        entity.setInstallStatus(this.installStatus != null ? this.installStatus : AppEntity.INSTALL_STATUS_UNINSTALLED);
        entity.setVersion(this.version);
        entity.setUserIds(this.userIds);
        entity.setDeptIds(this.deptIds);
        entity.setRoleIds(this.roleIds);
        entity.setPermission(this.permission);
        entity.setAppConfig(this.appConfig);
        entity.setExtend1(this.extend1);
        entity.setExtend2(this.extend2);
        entity.setExtend3(this.extend3);
        entity.setRemark(this.remark);
        return entity;
    }
}
