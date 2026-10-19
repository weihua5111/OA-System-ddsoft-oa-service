package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统基础配置实体
 *
 * @author 陈伟华
 */
@Data
@TableName("system_basic_config")
public class SystemBasicConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 配置键 */
    private String configKey;

    /** 生效用户 */
    private String effectiveUser;

    /** 生效部门 */
    @TableField("effective_dept")
    private String effectiveDepartment;

    /** 生效角色 */
    private String effectiveRole;

    /** 是否启用 */
    private Integer enabled;

    /** 是否默认 */
    private Integer isDefault;

    // ========== 数据列 ==========

    /** 显示地址栏 */
    @TableField("show_address_bar")
    private Integer showAddressBar;

    /** 地址栏可编辑 */
    @TableField("address_bar_editable")
    private Integer addressBarEditable;

    /** URL 打开方式 */
    @TableField("url_open_method")
    private String urlOpenMethod;

    /** 标签栏位置 */
    @TableField("tab_position")
    private String tabPosition;

    /** 显示标题栏 */
    @TableField("show_title_bar")
    private Integer showTitleBar;

    /** 显示标签栏 */
    @TableField("show_tab_bar")
    private Integer showTabBar;

    /** 合并标题栏标签栏 */
    @TableField("merge_title_tab_bar")
    private Integer mergeTitleBarTabBar;

    /** 合并栏顺序 */
    @TableField("merge_bar_order")
    private String mergeBarOrder;

    /** 垂直标签菜单 */
    @TableField("vertical_tab_menu")
    private Integer verticalTabMenu;

    /** 新标签页默认名称 */
    @TableField("new_tab_default_name")
    private String newTabDefaultName;

    /** 新标签页默认URL（20261019-chenweihua 新增：留空回退客户端内置默认页） */
    @TableField("new_tab_default_url")
    private String newTabDefaultUrl;

    /** 标题栏高度 */
    @TableField("title_bar_height")
    private Integer titleBarHeight;

    /** 标签栏高度 */
    @TableField("tab_bar_height")
    private Integer tabBarHeight;

    /** 按钮高度 */
    @TableField("button_height")
    private Integer buttonHeight;

    /** 用户头像高度 */
    @TableField("user_avatar_height")
    private Integer userAvatarHeight;

    /** 标签页签高度 */
    @TableField("tab_tab_height")
    private Integer tabTabHeight;

    /** 窗口控制按钮大小 */
    @TableField("window_control_button_size")
    private Integer windowControlButtonSize;

    /** 窗口控制图标大小 */
    @TableField("window_control_icon_size")
    private Integer windowControlIconSize;

    /** 标题栏背景色 */
    @TableField("title_bar_bg_color")
    private String titleBarBgColor;

    /** 标签栏背景色 */
    @TableField("tab_bar_bg_color")
    private String tabBarBgColor;

    /** 标签默认背景色 */
    @TableField("tab_default_bg")
    private String tabDefaultBg;

    /** 标签默认文字色 */
    @TableField("tab_default_text_color")
    private String tabDefaultTextColor;

    /** 标签默认字号 */
    @TableField("tab_default_font_size")
    private Integer tabDefaultFontSize;

    /** 标签激活背景色 */
    @TableField("tab_active_bg")
    private String tabActiveBg;

    /** 标签激活文字色 */
    @TableField("tab_active_text_color")
    private String tabActiveTextColor;

    /** 标签激活字号 */
    @TableField("tab_active_font_size")
    private Integer tabActiveFontSize;

    /** 标签激活边框色 */
    @TableField("tab_active_border_color")
    private String tabActiveBorderColor;

    /** 标签默认关闭按钮色 */
    @TableField("tab_default_close_color")
    private String tabDefaultCloseColor;

    /** 标签激活关闭按钮色 */
    @TableField("tab_active_close_color")
    private String tabActiveCloseColor;

    /** 标签圆角 */
    @TableField("tab_border_radius")
    private String tabBorderRadius;

    /** 显示书签栏 */
    @TableField("show_bookmarks")
    private Integer showBookmarks;

    /** 锁屏背景 */
    @TableField("lock_screen_background")
    private String lockScreenBackground;

    /** 选中标签样式 */
    @TableField("selected_tab_style")
    private String selectedTabStyle;

    // ========== 设置页全量生效配置（20261020-chenweihua 新增29列：数组类JSON文本、布尔类1/0、主题整包快照） ==========

    /** 标签栏按钮组配置（JSON数组文本） */
    @TableField("tab_bar_buttons")
    private String tabBarButtons;

    /** 自定义按钮总开关（1/0） */
    @TableField("custom_button")
    private Integer customButton;

    /** 自定义按钮组（JSON数组文本） */
    @TableField("custom_buttons")
    private String customButtons;

    /** 系统右键菜单项配置（JSON数组文本） */
    @TableField("context_menu_items")
    private String contextMenuItems;

    /** 自定义右键菜单总开关（1/0） */
    @TableField("custom_context_menu")
    private Integer customContextMenu;

    /** 自定义右键菜单项配置（JSON数组文本） */
    @TableField("custom_context_menu_items")
    private String customContextMenuItems;

    /** 排除系统右键菜单页面名单（JSON数组文本） */
    @TableField("excluded_pages")
    private String excludedPages;

    /** 启用悬浮球（1/0） */
    @TableField("float_enabled")
    private Integer floatEnabled;

    /** 悬浮球允许拖动（1/0） */
    @TableField("allow_drag")
    private Integer allowDrag;

    /** 悬浮球允许拖动2（1/0） */
    @TableField("allow_drag2")
    private Integer allowDrag2;

    /** 悬浮球显示文字（1/0，对应客户端 settings.showText，列名加前缀防歧义） */
    @TableField("float_show_text")
    private Integer floatShowText;

    /** 悬浮球背景色 */
    @TableField("float_bg_color")
    private String floatBgColor;

    /** 悬浮球字体大小（文本含单位，对应客户端 settings.fontSize） */
    @TableField("float_font_size")
    private String floatFontSize;

    /** 悬浮球圆角度（文本含单位，对应客户端 settings.borderRadius） */
    @TableField("float_border_radius")
    private String floatBorderRadius;

    /** 悬浮球宽度（文本含单位） */
    @TableField("float_width")
    private String floatWidth;

    /** 自定义悬浮应用总开关（1/0） */
    @TableField("custom_float_app")
    private Integer customFloatApp;

    /** 自定义悬浮应用组（JSON数组文本） */
    @TableField("custom_float_apps")
    private String customFloatApps;

    /** 当前生效URL黑名单（JSON数组文本） */
    @TableField("current_blacklist")
    private String currentBlacklist;

    /** 当前生效URL白名单（JSON数组文本） */
    @TableField("current_whitelist")
    private String currentWhitelist;

    /** 当前访问监控关键词 */
    @TableField("current_monitoring_keywords")
    private String currentMonitoringKeywords;

    /** 内容过滤开关（1/0） */
    @TableField("content_filtering")
    private Integer contentFiltering;

    /** 内容监控开关（1/0） */
    @TableField("content_monitoring")
    private Integer contentMonitoring;

    /** 智能拦截开关（1/0） */
    @TableField("smart_interception")
    private Integer smartInterception;

    /** 内容分析开关（1/0） */
    @TableField("content_analysis")
    private Integer contentAnalysis;

    /** 主题快照（JSON文本：currentThemeId/customTheme/styleOverrides/manuallySetColors） */
    @TableField("theme_snapshot")
    private String themeSnapshot;

    /** 用户姓名（可编辑，对应客户端 settings.name；载荷键 userName 避让行标题 name） */
    @TableField("user_name")
    private String userName;

    /** 用户邮箱（可编辑，对应客户端 settings.email） */
    @TableField("user_email")
    private String userEmail;

    /** 用户头像地址（对应客户端 settings.avatarUrl） */
    @TableField("avatar_url")
    private String avatarUrl;

    /** 后台服务器地址（可编辑，对应客户端 settings.backendServer） */
    @TableField("backend_server")
    private String backendServer;

    // ========== 审计字段 ==========

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}
