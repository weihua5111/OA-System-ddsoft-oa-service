package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 设备许可配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_device_license")
public class DeviceLicense implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 许可类型 ====================
    /** 许可类型，pc-PC端，desktop-桌面端，mobile-移动端 */
    private String licenseType;

    /** 许可名称 */
    private String licenseName;

    // ==================== 设备信息 ====================
    /** 设备名称 */
    private String deviceName;

    /** 设备唯一标识 */
    private String deviceId;

    /** 设备信息（JSON） */
    private String deviceInfo;

    /** MAC地址 */
    private String macAddress;

    /** IP地址 */
    private String ipAddress;

    // ==================== 有效期 ====================
    /** 生效开始时间 */
    private LocalDateTime effectiveStart;

    /** 生效结束时间 */
    private LocalDateTime effectiveEnd;

    // ==================== 设备数量限制 ====================
    /** 最大设备数 */
    private Integer maxDevices;

    /** 当前设备数 */
    private Integer currentDevices;

    // ==================== 启用状态 ====================
    /** 是否启用，0-禁用，1-启用 */
    private String isEnabled;

    // ==================== 限制条件 ====================
    /** 按角色限制 */
    private String restrictByRole;

    /** 按用户限制 */
    private String restrictByUser;

    /** 按部门限制 */
    private String restrictByDept;

    /** 角色ID列表（JSON） */
    private String roleIds;

    /** 用户ID列表（JSON） */
    private String userIds;

    /** 部门ID列表（JSON） */
    private String deptIds;

    // ==================== 白名单 黑名单 ====================
    /** 白名单列表（JSON） */
    private String whitelist;

    /** 黑名单列表（JSON） */
    private String blacklist;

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
    public static final String LICENSE_TYPE_PC = "pc";
    public static final String LICENSE_TYPE_DESKTOP = "desktop";
    public static final String LICENSE_TYPE_MOBILE = "mobile";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";

    // ==================== 业务方法 ====================
    /**
     * 检查设备是否在白名单中
     */
    public boolean isInWhitelist(String deviceIdentifier) {
        if (whitelist == null || whitelist.isEmpty()) {
            return true; // 无白名单，默认允许
        }
        return whitelist.contains(deviceIdentifier);
    }

    /**
     * 检查设备是否在黑名单中
     */
    public boolean isInBlacklist(String deviceIdentifier) {
        if (blacklist == null || blacklist.isEmpty()) {
            return false; // 无黑名单，默认允许
        }
        return blacklist.contains(deviceIdentifier);
    }

    /**
     * 检查是否超过设备数限制
     */
    public boolean isOverDeviceLimit() {
        if (maxDevices == null || maxDevices <= 0) {
            return false; // 无限制
        }
        if (currentDevices == null) {
            currentDevices = 0;
        }
        return currentDevices >= maxDevices;
    }
}

