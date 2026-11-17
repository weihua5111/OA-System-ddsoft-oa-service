package org.flowengine.crm.attendance.domain.enums;

/**
 * 外勤签到类型枚举
 */
public enum OutsideCheckTypeEnum {

    /**
     * 出差
     */
    BUSINESS_TRIP("1", "出差"),

    /**
     * 外出
     */
    OUTSIDE("2", "外出"),

    /**
     * 其他
     */
    OTHER("3", "其他");

    private final String code;
    private final String description;

    OutsideCheckTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static OutsideCheckTypeEnum getByCode(String code) {
        for (OutsideCheckTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
}