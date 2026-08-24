package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户快捷方式实体
 * 用户自定义的快捷方式配置
 */
@Data
@TableName("sys_portal_shortcut")
public class PortalShortcutEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private String id;

    /** 用户ID */
    private Long userId;

    /** 快捷方式名称 */
    private String name;

    /** 快捷方式图标 */
    private String icon;

    /** 快捷方式URL */
    private String url;

    /** 快捷方式类型（system=系统应用, custom=自定义链接） */
    private String shortcutType;

    /** 外部应用标识 */
    private String externalApp;

    /** 排序号 */
    private Integer sortNo;

    /** 状态（0=正常，1=停用） */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志（0=存在，1=删除） */
    @TableField("del_flag")
    private String delFlag;

    // ==================== 常量定义 ====================

    public static final String SHORTCUT_TYPE_SYSTEM = "system";
    public static final String SHORTCUT_TYPE_CUSTOM = "custom";

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";

    // 系统预定义快捷方式
    public static final String APP_APPROVE = "approve";
    public static final String APP_ATTENDANCE = "attendance";
    public static final String APP_CALENDAR = "calendar";
    public static final String APP_MAIL = "mail";
    public static final String APP_DRIVE = "drive";
    public static final String APP_MEETING = "meeting";
    public static final String APP_REPORT = "report";
    public static final String APP_CONTACT = "contact";
}
