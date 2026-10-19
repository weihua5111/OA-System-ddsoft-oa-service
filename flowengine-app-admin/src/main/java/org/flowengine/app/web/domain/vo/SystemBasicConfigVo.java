package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 基础配置VO
 *
 * 20261019-chenweihua 补齐全部数据字段：原实现只有元字段（id/name/作用域等），
 * 导致 /get、/page、/get-matched、/get-current 返回体不携带任何配置数据，
 * 前端从后端回读整条链路为空（只能依赖 localStorage）。
 */
@Data
public class SystemBasicConfigVo {
    private Long id;
    private String name;
    private String configKey;
    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;
    private Integer enabled;
    private Integer isDefault;
    private Long createUser;
    private String creator;
    private String createTime;
    private String updateTime;

    // ========== 数据字段（与实体/Bo 一一对应，供前端回读整条配置） ==========
    private Integer showAddressBar;
    private Integer addressBarEditable;
    private String urlOpenMethod;
    private String tabPosition;
    private Integer showTitleBar;
    private Integer showTabBar;
    private Integer mergeTitleBarTabBar;
    private String mergeBarOrder;
    private Integer verticalTabMenu;
    private String newTabDefaultName;
    /** 新标签页默认URL（20261019-chenweihua 新增） */
    private String newTabDefaultUrl;
    private Integer titleBarHeight;
    private Integer tabBarHeight;
    private Integer buttonHeight;
    private Integer userAvatarHeight;
    private Integer tabTabHeight;
    private Integer windowControlButtonSize;
    private Integer windowControlIconSize;
    private String titleBarBgColor;
    private String tabBarBgColor;
    private String tabDefaultBg;
    private String tabDefaultTextColor;
    private Integer tabDefaultFontSize;
    private String tabActiveBg;
    private String tabActiveTextColor;
    private Integer tabActiveFontSize;
    private String tabActiveBorderColor;
    private String tabDefaultCloseColor;
    private String tabActiveCloseColor;
    private String tabBorderRadius;
    private Integer showBookmarks;
    private String lockScreenBackground;
    private String selectedTabStyle;

    // ========== 设置页全量生效配置（20261020-chenweihua 与实体29新列一一对应，供前端 get-current 整条回读） ==========
    private String tabBarButtons;
    private Integer customButton;
    private String customButtons;
    private String contextMenuItems;
    private Integer customContextMenu;
    private String customContextMenuItems;
    private String excludedPages;
    private Integer floatEnabled;
    private Integer allowDrag;
    private Integer allowDrag2;
    private Integer floatShowText;
    private String floatBgColor;
    private String floatFontSize;
    private String floatBorderRadius;
    private String floatWidth;
    private Integer customFloatApp;
    private String customFloatApps;
    private String currentBlacklist;
    private String currentWhitelist;
    private String currentMonitoringKeywords;
    private Integer contentFiltering;
    private Integer contentMonitoring;
    private Integer smartInterception;
    private Integer contentAnalysis;
    private String themeSnapshot;
    private String userName;
    private String userEmail;
    private String avatarUrl;
    private String backendServer;
}
