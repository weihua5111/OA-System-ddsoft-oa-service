package org.flowengine.filemanager.domain.model.filemanager.value;

import lombok.Getter;

/**
 * 20260402-分享状态值对象
 *
 * 表示文件分享的不同状态
 * 值对象是不可变的，只能通过工厂方法创建
 *
 * @author 陈伟华
 */
@Getter
public enum ShareStatus {

    /** 有效 */
    VALID("valid", "有效"),

    /** 已过期 */
    EXPIRED("expired", "已过期"),

    /** 未生效 */
    NOT_EFFECTIVE("not_effective", "未生效"),

    /** 已删除 */
    DELETED("deleted", "已删除"),

    /** 已取消 */
    CANCELLED("cancelled", "已取消");

    /** 状态码 */
    private final String code;

    /** 状态描述 */
    private final String description;

    ShareStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 20260402-根据状态码获取枚举
     *
     * @param code 状态码
     * @return 对应的枚举值，如果未找到则返回null
     */
    public static ShareStatus fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (ShareStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 20260402-检查是否为可用状态
     *
     * @param code 状态码
     * @return true 表示可用
     */
    public static boolean isAvailable(String code) {
        return VALID.code.equals(code);
    }

    /**
     * 20260402-检查是否已失效
     *
     * @param code 状态码
     * @return true 表示已失效
     */
    public static boolean isUnavailable(String code) {
        return EXPIRED.code.equals(code)
                || NOT_EFFECTIVE.code.equals(code)
                || DELETED.code.equals(code)
                || CANCELLED.code.equals(code);
    }

    /**
     * 20260402-检查是否为有效状态
     *
     * @return true 表示有效
     */
    public boolean isValid() {
        return this == VALID;
    }

    /**
     * 20260402-检查是否已过期
     *
     * @return true 表示已过期
     */
    public boolean isExpired() {
        return this == EXPIRED;
    }

    /**
     * 20260402-检查是否已删除
     *
     * @return true 表示已删除
     */
    public boolean isDeleted() {
        return this == DELETED;
    }

    /**
     * 20260402-从分享对象判断状态
     *
     * @param delFlag 删除标志
     * @param effectiveTime 生效时间
     * @param expireTime 过期时间
     * @return 对应的状态枚举
     */
    public static ShareStatus determineStatus(String delFlag, java.time.LocalDateTime effectiveTime,
                                               java.time.LocalDateTime expireTime) {
        if ("1".equals(delFlag)) {
            return DELETED;
        }

        java.time.LocalDateTime now = java.time.LocalDateTime.now();

        if (effectiveTime != null && now.isBefore(effectiveTime)) {
            return NOT_EFFECTIVE;
        }

        if (expireTime != null && now.isAfter(expireTime)) {
            return EXPIRED;
        }

        return VALID;
    }
}
