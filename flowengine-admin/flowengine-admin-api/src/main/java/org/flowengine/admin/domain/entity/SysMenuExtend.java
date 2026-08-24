package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 菜单扩展实体 - 存储验证、样式、微标等扩展配置
 * 
 * <p>
 * 扩展字段说明:
 * <ul>
 *   <li>验证配置: 密码验证、手机验证、用户验证、部门验证、角色验证等</li>
 *   <li>样式配置: 选中颜色、字体大小、背景颜色等</li>
 *   <li>微标配置: 微标显示、接口URL、刷新间隔等</li>
 *   <li>右键菜单: 自定义右键菜单绑定</li>
 *   <li>更多菜单: 更多类型、URL、样式等</li>
 * </ul>
 */
@Data
@TableName("sys_menu_extend")
public class SysMenuExtend implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 菜单ID (主键) */
    @TableId
    private Long menuId;

    // ==================== 验证配置 ====================
    
    /**
     * 验证类型:
     * 0-无验证
     * 1-密码验证
     * 2-手机验证
     * 3-用户验证
     * 4-部门验证
     * 5-角色验证
     */
    private Integer verifyType;

    /** 验证密码 (BCrypt加密) */
    private String verifyPassword;

    /** 验证缓存时间(分钟) */
    private Integer verifyCacheMinutes;

    // ==================== 指定用户/部门/角色 ====================

    /** 指定用户ID列表 (逗号分隔) */
    private String verifyUserIds;

    /** 指定部门ID列表 (逗号分隔) */
    private String verifyDeptIds;

    /** 指定角色ID列表 (逗号分隔) */
    private String verifyRoleIds;

    public Integer getVerifyCacheMinutes() {
        return verifyCacheMinutes;
    }

    // ==================== 样式配置 ====================
    
    /** 选中颜色 */
    private String selectedColor;

    /** 选中字体大小 */
    private String selectedFontSize;

    /** 选中字体粗细 */
    private String selectedFontWeight;

    /** 背景颜色 */
    private String backgroundColor;

    /** 字体大小 */
    private String fontSize;

    /** 图标类型: iconify-Iconify图标, local-本地上传 */
    private String iconType;

    // ==================== 微标配置 ====================
    
    /** 是否显示微标: on-显示, off-不显示 */
    private String microscale;

    /** 微标接口URL */
    private String microscaleUrl;

    /** 请求方法: GET/POST */
    private String microscaleMethod;

    /** 刷新间隔(秒) */
    private Integer microscaleInterval;

    /** 徽标格式: dot-圆点, normal-普通数字 */
    private String badgeFormat;

    /** 徽标位置: left-top-左上, right-top-右上, left-bottom-左下, right-bottom-右下 */
    private String badgePosition;

    // ==================== 右键菜单 ====================
    
    /** 自定义右键菜单ID */
    private Long contextMenuId;

    // ==================== 更多菜单 ====================
    
    /** 更多类型: remaining-剩余菜单, assign_url-指定URL, assign_menu-指定菜单 */
    private String moreType;

    /** 指定URL */
    private String moreUrl;

    /** 更多样式 */
    private String moreCss;

    // ==================== 扩展数据 ====================
    
    /** 扩展JSON数据 */
    private String extData;

    // ==================== 审计字段 ====================
    
    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // ==================== 常量定义 ====================
    
    /** 验证类型常量 */
    public static final class VerifyType {
        /** 无验证 */
        public static final int NONE = 0;
        /** 密码验证 */
        public static final int PASSWORD = 1;
        /** 手机验证 */
        public static final int PHONE = 2;
        /** 用户验证 */
        public static final int USER = 3;
        /** 部门验证 */
        public static final int DEPT = 4;
        /** 角色验证 */
        public static final int ROLE = 5;

        private VerifyType() {}
    }

    /** 图标类型常量 */
    public static final class IconType {
        /** Iconify图标 */
        public static final String ICONIFY = "iconify";
        /** 本地上传 */
        public static final String LOCAL = "local";

        private IconType() {}
    }

    /** 徽标格式常量 */
    public static final class BadgeFormat {
        /** 圆点 */
        public static final String DOT = "dot";
        /** 普通数字 */
        public static final String NORMAL = "normal";

        private BadgeFormat() {}
    }

    /** 徽标位置常量 */
    public static final class BadgePosition {
        /** 左上 */
        public static final String LEFT_TOP = "left-top";
        /** 右上 */
        public static final String RIGHT_TOP = "right-top";
        /** 左下 */
        public static final String LEFT_BOTTOM = "left-bottom";
        /** 右下 */
        public static final String RIGHT_BOTTOM = "right-bottom";

        private BadgePosition() {}
    }

    /** 更多类型常量 */
    public static final class MoreType {
        /** 剩余菜单 */
        public static final String REMAINING = "remaining";
        /** 指定URL */
        public static final String ASSIGN_URL = "assign_url";
        /** 指定菜单 */
        public static final String ASSIGN_MENU = "assign_menu";

        private MoreType() {}
    }
}
