package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 个人设置 - IP白名单黑名单配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_ip_whitelist")
public class IpWhitelist implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 规则类型 ====================
    /** 规则类型，whitelist-白名单，blacklist-黑名单 */
    private String ruleType;

    /** 规则名称 */
    private String ruleName;

    // ==================== IP地址配置 ====================
    /** IP地址 */
    private String ipAddress;

    /** IP范围开始 */
    private String ipRangeStart;

    /** IP范围结束 */
    private String ipRangeEnd;

    /** CIDR掩码（如 192.168.1.0/24） */
    private String cidrMask;

    /** 描述 */
    private String description;

    // ==================== 启用状态 ====================
    /** 是否启用，0-禁用，1-启用 */
    private String isEnabled;

    // ==================== 有效期 ====================
    /** 生效开始时间 */
    private LocalDateTime effectiveStart;

    /** 生效结束时间 */
    private LocalDateTime effectiveEnd;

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

    // ==================== 安全配置 ====================
    /** 优先级（数字越大优先级越高） */
    private Integer priority;

    /** 失败次数（用于绑单员自动锁定） */
    private Integer failCount;

    /** 锁定时长（分钟，0表示永久） */
    private Integer failDuration;

    // ==================== 通用字段 ====================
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
    public static final String RULE_TYPE_WHITELIST = "whitelist";
    public static final String RULE_TYPE_BLACKLIST = "blacklist";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";

    // ==================== 业务方法 ====================
    /**
     * 检查IP是否在有效期内
     */
    public boolean isWithinEffectivePeriod() {
        LocalDateTime now = LocalDateTime.now();
        if (effectiveStart != null && now.isBefore(effectiveStart)) {
            return false;
        }
        if (effectiveEnd != null && now.isAfter(effectiveEnd)) {
            return false;
        }
        return true;
    }

    /**
     * 检查指定IP是否匹配此规则
     */
    public boolean matches(String ip) {
        if (!ENABLED.equals(isEnabled) || !isWithinEffectivePeriod()) {
            return false;
        }

        // 精确匹配
        if (ipAddress != null && !ipAddress.isEmpty()) {
            if (ipAddress.equals(ip)) {
                return true;
            }
        }

        // IP范围匹配
        if (ipRangeStart != null && ipRangeEnd != null && !ipRangeStart.isEmpty() && !ipRangeEnd.isEmpty()) {
            if (compareIp(ip, ipRangeStart) >= 0 && compareIp(ip, ipRangeEnd) <= 0) {
                return true;
            }
        }

        // CIDR匹配
        if (cidrMask != null && !cidrMask.isEmpty()) {
            return matchesCidr(ip, cidrMask);
        }

        return false;
    }

    /**
     * 比较两个IP地址的大小
     */
    private int compareIp(String ip1, String ip2) {
        long[] ip1Parts = parseIp(ip1);
        long[] ip2Parts = parseIp(ip2);
        for (int i = 0; i < 4; i++) {
            if (ip1Parts[i] < ip2Parts[i]) return -1;
            if (ip1Parts[i] > ip2Parts[i]) return 1;
        }
        return 0;
    }

    /**
     * 解析IP地址为长整数数组
     */
    private long[] parseIp(String ip) {
        long[] parts = new long[4];
        String[] segments = ip.split("\\.");
        for (int i = 0; i < 4 && i < segments.length; i++) {
            parts[i] = Long.parseLong(segments[i].trim());
        }
        return parts;
    }

    /**
     * CIDR匹配
     */
    private boolean matchesCidr(String ip, String cidr) {
        try {
            String[] parts = cidr.split("/");
            if (parts.length != 2) {
                return false;
            }
            String networkAddress = parts[0];
            int prefixLength = Integer.parseInt(parts[1]);

            long ipNum = ipToLong(ip);
            long networkNum = ipToLong(networkAddress);
            long mask = (0xFFFFFFFFL << (32 - prefixLength)) & 0xFFFFFFFFL;

            return (ipNum & mask) == (networkNum & mask);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * IP地址转长整数
     */
    private long ipToLong(String ip) {
        long result = 0;
        String[] parts = ip.split("\\.");
        for (int i = 0; i < 4; i++) {
            result = (result << 8) | Long.parseLong(parts[i].trim());
        }
        return result;
    }
}

