package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - App端TabBar配置实体（uniapp配置）
 * 参考若依 AppIcon实现
 *
 * @author ChenWeihua
 */
@Data
@TableName("sys_app_tabbar")
public class AppTabbar implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 基本配置 ====================
    /** TabBar名称 */
    private String name;

    /** 页面标题 */
    private String title;

    /** 路由路径/URL */
    private String url;

    /** 类型，tab-标签页，link-链接 */
    private String type;

    /** 打开方式，_self-当前页，_blank-新窗口 */
    private String openType;

    /** 位置/排序 */
    private Integer position;

    // ==================== 图标配置 ====================
    /** 默认图标 */
    private String icon;

    /** 选中图标 */
    private String selectedIcon;

    /** 图标大小 */
    private Integer iconSize;

    /** 是否显示图标 */
    private Integer showIcon;

    /** 图标颜色 */
    private String iconColor;

    // ==================== 文字配置 ====================
    /** 显示文字 */
    private String text;

    /** 文字大小 */
    private Integer fontSize;

    /** 文字颜色 */
    private String textColor;

    /** 是否显示文字 */
    private Integer showText;

    // ==================== 徽标配置 ====================
    /** 徽标内容 */
    private String badge;

    /** 徽标颜色 */
    private String badgeColor;

    /** 是否显示徽标 */
    private Integer showBadge;

    // ==================== 功能配置 ====================
    /** 是否启用 */
    private String enabled;

    /** 是否可选中 */
    private Integer isCheck;

    /** 是否显示红点 */
    private Integer showRedDot;

    // ==================== 权限配置 ====================
    /** 生效用户ID(JSON数组) */
    private String userIds;

    /** 生效部门ID(JSON数组) */
    private String deptIds;

    /** 生效角色ID(JSON数组) */
    private String roleIds;

    // ==================== 样式配置 ====================
    /** 背景颜色 */
    private String backgroundColor;

    /** 边框颜色 */
    private String borderColor;

    /** 自定义样式 */
    private String customStyle;

    // ==================== 通用字段 ====================
    /** 排序 */
    private Integer sort;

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

    // ==================== 显式 getter/setter 方法（JDK 25 兼容性）====================
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getOpenType() { return openType; }
    public void setOpenType(String openType) { this.openType = openType; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getSelectedIcon() { return selectedIcon; }
    public void setSelectedIcon(String selectedIcon) { this.selectedIcon = selectedIcon; }
    public Integer getIconSize() { return iconSize; }
    public void setIconSize(Integer iconSize) { this.iconSize = iconSize; }
    public Integer getShowIcon() { return showIcon; }
    public void setShowIcon(Integer showIcon) { this.showIcon = showIcon; }
    public String getIconColor() { return iconColor; }
    public void setIconColor(String iconColor) { this.iconColor = iconColor; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public Integer getFontSize() { return fontSize; }
    public void setFontSize(Integer fontSize) { this.fontSize = fontSize; }
    public String getTextColor() { return textColor; }
    public void setTextColor(String textColor) { this.textColor = textColor; }
    public Integer getShowText() { return showText; }
    public void setShowText(Integer showText) { this.showText = showText; }
    public String getBadge() { return badge; }
    public void setBadge(String badge) { this.badge = badge; }
    public String getBadgeColor() { return badgeColor; }
    public void setBadgeColor(String badgeColor) { this.badgeColor = badgeColor; }
    public Integer getShowBadge() { return showBadge; }
    public void setShowBadge(Integer showBadge) { this.showBadge = showBadge; }
    public String getEnabled() { return enabled; }
    public void setEnabled(String enabled) { this.enabled = enabled; }
    public Integer getIsCheck() { return isCheck; }
    public void setIsCheck(Integer isCheck) { this.isCheck = isCheck; }
    public Integer getShowRedDot() { return showRedDot; }
    public void setShowRedDot(Integer showRedDot) { this.showRedDot = showRedDot; }
    public String getUserIds() { return userIds; }
    public void setUserIds(String userIds) { this.userIds = userIds; }
    public String getDeptIds() { return deptIds; }
    public void setDeptIds(String deptIds) { this.deptIds = deptIds; }
    public String getRoleIds() { return roleIds; }
    public void setRoleIds(String roleIds) { this.roleIds = roleIds; }
    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
    public String getBorderColor() { return borderColor; }
    public void setBorderColor(String borderColor) { this.borderColor = borderColor; }
    public String getCustomStyle() { return customStyle; }
    public void setCustomStyle(String customStyle) { this.customStyle = customStyle; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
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

    // ==================== 常量定义 ====================
    public static final String TYPE_TAB = "tab";
    public static final String TYPE_LINK = "link";

    public static final String OPEN_TYPE_SELF = "_self";
    public static final String OPEN_TYPE_BLANK = "_blank";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

