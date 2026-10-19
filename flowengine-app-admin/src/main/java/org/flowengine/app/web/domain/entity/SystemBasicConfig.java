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
