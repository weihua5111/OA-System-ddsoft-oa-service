package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 演示模式配置实体
 * 参考若依演示模式设置功能
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_demo_config")
public class DemoConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 是否启用演示模式，0-关闭，1-开启 */
    private String enabled;

    /** 演示模式名称 */
    private String name;

    /** 演示模式描述 */
    private String description;

    /** 是否允许数据修改，0-不允许，1-允许 */
    private String allowModify;

    /** 是否显示演示标识，0-不显示，1-显示 */
    private String showDemoBadge;

    /** 演示数据保留天数 */
    private Integer dataRetentionDays;

    /** 自动重置时间(Cron表达式) */
    private String autoResetCron;

    /** 是否自动重置，0-不自动，1-自动 */
    private String autoReset;

    // ==================== 演示用户配置 ====================

    /** 演示用户名 */
    private String demoUsername;

    /** 演示密码 */
    private String demoPassword;

    /** 演示用户ID */
    private Long demoUserId;

    /** 演示角色ID */
    private Long demoRoleId;

    // ==================== 界面限制配置 ====================

    /** 是否禁用导出，0-不要用，1-禁用 */
    private String disableExport;

    /** 是否禁用打印，0-不要用，1-禁用 */
    private String disablePrint;

    /** 是否禁用下载，0-不要用，1-禁用 */
    private String disableDownload;

    /** 是否禁用复制，0-不要用，1-禁用 */
    private String disableCopy;

    // ==================== 水印配置 ====================

    /** 是否显示水印，0-不显示，1-显示 */
    private String showWatermark;

    /** 水印内容 */
    private String watermarkContent;

    /** 水印透明度 */
    private String watermarkOpacity;

    // ==================== 其他配置 ====================

    /** 访问限制，0-无限制，1-IP限制 */
    private String accessLimit;

    /** 允许访问的IP(JSON数组) */
    private String allowedIps;

    /** 访问次数限制 */
    private Integer maxAccessCount;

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

    // ==================== 常量定义 ====================

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

