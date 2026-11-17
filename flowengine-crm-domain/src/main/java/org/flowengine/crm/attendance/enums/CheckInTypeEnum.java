package org.flowengine.crm.attendance.domain.enums;

/**
 * 打卡类型枚举
 */
public enum CheckInTypeEnum {

    /**
     * 上班打卡
     */
    CHECK_IN("1", "上班打卡"),

    /**
     * 下班打卡
     */
    CHECK_OUT("2", "下班打卡");

    private final String code;
    private final String description;

    CheckInTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static CheckInTypeEnum getByCode(String code) {
        for (CheckInTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
}