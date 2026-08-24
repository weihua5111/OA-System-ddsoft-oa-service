package org.flowengine.market.domain.model.value;

/**
 * 公告级别值对象
 * <p>
 * 表示公告的重要程度级别，用于区分不同类型的公告。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public enum NoticeLevel {

    /** 普通公告 */
    NORMAL("normal", "普通公告", 1),

    /** 重要公告 */
    IMPORTANT("important", "重要公告", 2),

    /** 紧急公告 */
    URGENT("urgent", "紧急公告", 3),

    /** 系统公告 */
    SYSTEM("system", "系统公告", 4);

    private final String code;
    private final String description;
    private final int priority;

    NoticeLevel(String code, String description, int priority) {
        this.code = code;
        this.description = description;
        this.priority = priority;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public int getPriority() {
        return priority;
    }

    /**
     * 根据编码获取级别
     *
     * @param code 级别编码
     * @return NoticeLevel
     */
    public static NoticeLevel fromCode(String code) {
        if (code == null) {
            return NORMAL;
        }
        for (NoticeLevel level : values()) {
            if (level.code.equals(code)) {
                return level;
            }
        }
        return NORMAL;
    }

    /**
     * 根据编码获取级别（兼容旧版type字段）
     *
     * @param type 类型编码
     * @return NoticeLevel
     */
    public static NoticeLevel fromType(String type) {
        if (type == null) {
            return NORMAL;
        }
        return switch (type.toLowerCase()) {
            case "system" -> SYSTEM;
            case "policy" -> IMPORTANT;
            case "guide" -> NORMAL;
            default -> NORMAL;
        };
    }

    /**
     * 判断是否需要高亮显示
     *
     * @return true-需要高亮
     */
    public boolean needsHighlight() {
        return this.priority >= IMPORTANT.priority;
    }

    /**
     * 判断是否是紧急公告
     *
     * @return true-紧急公告
     */
    public boolean isUrgent() {
        return this == URGENT;
    }
}
