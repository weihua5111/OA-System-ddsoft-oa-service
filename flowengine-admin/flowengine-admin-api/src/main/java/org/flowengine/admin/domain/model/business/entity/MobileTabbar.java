package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 个人设置 - 移动端TabBar配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_mobile_tabbar")
public class MobileTabbar implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置信息 ====================
    /** 配置名称 */
    private String configName;

    // ==================== 生效范围 ====================
    /** 生效用户ID列表（逗号分隔） */
    private String effectiveUser;

    /** 生效部门ID列表（逗号分隔） */
    private String effectiveDept;

    /** 生效角色ID列表（逗号分隔） */
    private String effectiveRole;

    // ==================== 启用状态 ====================
    /** 是否启用，0-禁用，1-启用 */
    private String isEnabled;

    // ==================== 按钮配置 ====================
    /** 是否自定义按钮：0-否，1-是 */
    private Integer customButton;

    /** 按钮高度 */
    private Integer buttonHeight;

    // ==================== 地址栏配置 ====================
    /** 显示地址栏 */
    private Integer showAddressBar;

    /** 地址栏可编辑 */
    private Integer addressBarEditable;

    /** URL打开方式 */
    private String urlOpenMethod;

    // ==================== TabBar配置 ====================
    /** TabBar位置 */
    private String tabPosition;

    /** 显示标题栏 */
    private Integer showTitleBar;

    /** 显示TabBar */
    private Integer showTabBar;

    /** 合并标题栏和TabBar */
    private Integer mergeTitleTabBar;

    /** 合并顺序 */
    private String mergeBarOrder;

    /** 垂直Tab菜单 */
    private Integer verticalTabMenu;

    /** 新标签页默认名称 */
    private String newTabDefaultName;

    // ==================== 高度和样式 ====================
    /** 标题栏高度 */
    private Integer titleBarHeight;

    /** TabBar高度 */
    private Integer tabBarHeight;

    /** TabBar背景色 */
    private String tabBarBgColor;

    // ==================== 按钮列表 ====================
    /** TabBar按钮列表（JSON数组） */
    private String tabBarButtons;

    /** 自定义按钮列表（JSON数组） */
    private String customButtons;

    // ==================== 通用字段 ====================
    /** 内容/备注 */
    private String content;

    /** 排序 */
    private Integer sort;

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
    public static final String URL_OPEN_METHOD_NEW_TAB = "newTab";
    public static final String URL_OPEN_METHOD_CURRENT_TAB = "currentTab";

    public static final String TAB_POSITION_BOTTOM = "bottom";
    public static final String TAB_POSITION_TOP = "top";
    public static final String TAB_POSITION_LEFT = "left";
    public static final String TAB_POSITION_RIGHT = "right";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";

    // ==================== 内部类- TabBar按钮 ====================
    @Data
    public static class TabBarButton implements Serializable {
        private String id;
        private String title;
        private String icon;
        private String activeIcon;
        private String url;
        private String urlType;
        private Integer sort;
        private Boolean showBadge;
        private String badge;
    }

    // ==================== 内部类- 自定义按钮 ====================
    @Data
    public static class CustomButton implements Serializable {
        private String id;
        private String title;
        private String icon;
        private String action;
        private String actionParams;
        private Integer sort;
    }
}

