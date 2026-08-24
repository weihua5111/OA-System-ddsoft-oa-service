package org.flowengine.admin.application.dto;

import jakarta.validation.constraints.NotNull;

import java.io.Serializable;

/**
 * 菜单扩展保存DTO
 * 
 * <p>
 * 用于配置菜单的验证方式、样式、徽章等个性化设置
 */
public class SysMenuExtendSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "菜单ID不能为空")
    private Long menuId;
    private Integer verifyType;
    private String verifyPassword;
    private Integer verifyCacheMinutes;
    private String verifyUserIds;
    private String verifyDeptIds;
    private String verifyRoleIds;
    private String selectedColor;
    private String selectedFontSize;
    private String selectedFontWeight;
    private String backgroundColor;
    private String fontSize;
    private String iconType;
    private String microscale;
    private String microscaleUrl;
    private String microscaleMethod;
    private Integer microscaleInterval;
    private String badgeFormat;
    private String badgePosition;
    private Long contextMenuId;
    private String moreType;
    private String moreUrl;
    private String moreCss;
    private String extData;

    public SysMenuExtendSaveDTO() {}

    public Long getMenuId() { return menuId; }
    public void setMenuId(Long menuId) { this.menuId = menuId; }

    public Integer getVerifyType() { return verifyType; }
    public void setVerifyType(Integer verifyType) { this.verifyType = verifyType; }

    public String getVerifyPassword() { return verifyPassword; }
    public void setVerifyPassword(String verifyPassword) { this.verifyPassword = verifyPassword; }

    public Integer getVerifyCacheMinutes() { return verifyCacheMinutes; }
    public void setVerifyCacheMinutes(Integer verifyCacheMinutes) { this.verifyCacheMinutes = verifyCacheMinutes; }

    public String getVerifyUserIds() { return verifyUserIds; }
    public void setVerifyUserIds(String verifyUserIds) { this.verifyUserIds = verifyUserIds; }

    public String getVerifyDeptIds() { return verifyDeptIds; }
    public void setVerifyDeptIds(String verifyDeptIds) { this.verifyDeptIds = verifyDeptIds; }

    public String getVerifyRoleIds() { return verifyRoleIds; }
    public void setVerifyRoleIds(String verifyRoleIds) { this.verifyRoleIds = verifyRoleIds; }

    public String getSelectedColor() { return selectedColor; }
    public void setSelectedColor(String selectedColor) { this.selectedColor = selectedColor; }

    public String getSelectedFontSize() { return selectedFontSize; }
    public void setSelectedFontSize(String selectedFontSize) { this.selectedFontSize = selectedFontSize; }

    public String getSelectedFontWeight() { return selectedFontWeight; }
    public void setSelectedFontWeight(String selectedFontWeight) { this.selectedFontWeight = selectedFontWeight; }

    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }

    public String getFontSize() { return fontSize; }
    public void setFontSize(String fontSize) { this.fontSize = fontSize; }

    public String getIconType() { return iconType; }
    public void setIconType(String iconType) { this.iconType = iconType; }

    public String getMicroscale() { return microscale; }
    public void setMicroscale(String microscale) { this.microscale = microscale; }

    public String getMicroscaleUrl() { return microscaleUrl; }
    public void setMicroscaleUrl(String microscaleUrl) { this.microscaleUrl = microscaleUrl; }

    public String getMicroscaleMethod() { return microscaleMethod; }
    public void setMicroscaleMethod(String microscaleMethod) { this.microscaleMethod = microscaleMethod; }

    public Integer getMicroscaleInterval() { return microscaleInterval; }
    public void setMicroscaleInterval(Integer microscaleInterval) { this.microscaleInterval = microscaleInterval; }

    public String getBadgeFormat() { return badgeFormat; }
    public void setBadgeFormat(String badgeFormat) { this.badgeFormat = badgeFormat; }

    public String getBadgePosition() { return badgePosition; }
    public void setBadgePosition(String badgePosition) { this.badgePosition = badgePosition; }

    public Long getContextMenuId() { return contextMenuId; }
    public void setContextMenuId(Long contextMenuId) { this.contextMenuId = contextMenuId; }

    public String getMoreType() { return moreType; }
    public void setMoreType(String moreType) { this.moreType = moreType; }

    public String getMoreUrl() { return moreUrl; }
    public void setMoreUrl(String moreUrl) { this.moreUrl = moreUrl; }

    public String getMoreCss() { return moreCss; }
    public void setMoreCss(String moreCss) { this.moreCss = moreCss; }

    public String getExtData() { return extData; }
    public void setExtData(String extData) { this.extData = extData; }
}