package org.flowengine.domain.model.form.value;

import lombok.Getter;

/**
 * 20260402-表单状态值对象
 *
 * 表示表单的不同状态，包括草稿、发布、禁用等
 * 值对象是不可变的，只能通过工厂方法创建
 *
 * @author 陈伟华
 */
@Getter
public enum FormStatus {

    /** 草稿 */
    DRAFT("0", "草稿"),

    /** 已发布 */
    PUBLISHED("1", "已发布"),

    /** 已禁用 */
    DISABLED("2", "已禁用"),

    /** 已删除 */
    DELETED("3", "已删除");

    /** 状态码 */
    private final String code;

    /** 状态描述 */
    private final String description;

    FormStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /** 兼容 service 调用的别名方法 */
    public String getDesc() {
        return this.description;
    }

    /**
     * 20260402-根据状态码获取枚举
     *
     * @param code 状态码
     * @return 对应的枚举值，如果未找到则返回null
     */
    public static FormStatus fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (FormStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 20260402-根据状态码获取枚举，如果未找到则返回默认值
     *
     * @param code 状态码
     * @param defaultStatus 默认状态
     * @return 对应的枚举值或默认值
     */
    public static FormStatus fromCodeOrDefault(String code, FormStatus defaultStatus) {
        FormStatus status = fromCode(code);
        return status != null ? status : defaultStatus;
    }

    /**
     * 20260402-检查是否为草稿状态
     *
     * @param code 状态码
     * @return true 表示是草稿
     */
    public static boolean isDraft(String code) {
        return DRAFT.code.equals(code);
    }

    /**
     * 20260402-检查是否为已发布状态
     *
     * @param code 状态码
     * @return true 表示已发布
     */
    public static boolean isPublished(String code) {
        return PUBLISHED.code.equals(code);
    }

    /**
     * 20260402-检查是否为可用状态（草稿或已发布）
     *
     * @param code 状态码
     * @return true 表示可用
     */
    public static boolean isAvailable(String code) {
        return DRAFT.code.equals(code) || PUBLISHED.code.equals(code);
    }

    /**
     * 20260402-检查是否已删除
     *
     * @param code 状态码
     * @return true 表示已删除
     */
    public static boolean isDeleted(String code) {
        return DELETED.code.equals(code);
    }

    /**
     * 20260402-检查是否可编辑
     *
     * @param code 状态码
     * @return true 表示可编辑
     */
    public boolean isEditable() {
        return this == DRAFT;
    }

    /**
     * 20260402-检查是否可发布
     *
     * @param code 状态码
     * @return true 表示可发布
     */
    public static boolean canPublish(String code) {
        return DRAFT.code.equals(code);
    }

    /**
     * 20260402-检查是否可禁用
     *
     * @param code 状态码
     * @return true 表示可禁用
     */
    public static boolean canDisable(String code) {
        return PUBLISHED.code.equals(code);
    }

    /**
     * 20260402-从整数值创建状态
     *
     * @param value 整数值
     * @return 对应的枚举值
     */
    public static FormStatus fromInt(Integer value) {
        if (value == null) {
            return DRAFT;
        }
        switch (value) {
            case 1:
                return PUBLISHED;
            case 2:
                return DISABLED;
            case 3:
                return DELETED;
            default:
                return DRAFT;
        }
    }
}
