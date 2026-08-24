package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 个人设置 - 通知设置配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_notification_setting")
public class NotificationSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置信息 ====================
    /** 配置名称 */
    private String configName;

    /** 配置类型，pc-桌面通知，email-邮件通知，sms-短信通知，dnd-勿扰模式 */
    private String configType;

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

    // ==================== PC桌面通知配置 ====================
    /** 桌面通知是否启用 */
    private Integer desktopNotifyEnabled;

    /** 桌面通知提示声音 */
    private Integer desktopNotifySound;

    /** 桌面通知角标 */
    private Integer desktopNotifyBadge;

    // ==================== 邮件通知配置 ====================
    /** 邮件通知是否启用 */
    private Integer emailEnabled;

    /** 邮件地址 */
    private String emailAddress;

    /** 邮件过滤关键词（JSON数组） */
    private String emailFilterKeywords;

    // ==================== 短信通知配置 ====================
    /** 短信通知是否启用 */
    private Integer smsEnabled;

    /** 手机号码 */
    private String smsPhone;

    /** 短信过滤关键词（JSON数组） */
    private String smsFilterKeywords;

    // ==================== 勿扰模式配置 ====================
    /** 勿扰模式是否启用 */
    private Integer dndEnabled;

    /** 勿扰开始时间 */
    private LocalTime dndStartTime;

    /** 勿扰结束时间 */
    private LocalTime dndEndTime;

    /** 勿扰期间是否允许重要通知 */
    private Integer dndAllowImportant;

    // ==================== 过滤配置 ====================
    /** 关键词过滤是否启用 */
    private Integer filterEnabled;

    /** 过滤关键词（JSON数组） */
    private String filterKeywords;

    /** 过滤动作，block-阻止，silent-静默 */
    private String filterAction;

    /** 静默关键词（JSON数组） */
    private String silenceKeywords;

    // ==================== 提醒配置 ====================
    /** 通知类型列表（JSON数组） */
    private String notifyTypes;

    /** 通知优先级：high-高，normal-普通，low-低 */
    private String notifyPriority;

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
    public static final String CONFIG_TYPE_PC = "pc";
    public static final String CONFIG_TYPE_EMAIL = "email";
    public static final String CONFIG_TYPE_SMS = "sms";
    public static final String CONFIG_TYPE_DND = "dnd";

    public static final String FILTER_ACTION_BLOCK = "block";
    public static final String FILTER_ACTION_SILENT = "silent";

    public static final String PRIORITY_HIGH = "high";
    public static final String PRIORITY_NORMAL = "normal";
    public static final String PRIORITY_LOW = "low";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

