package org.flowengine.crm.attendance.domain.enums;

/**
 * 打卡设备枚举
 */
public enum DeviceTypeEnum {

    /**
     * PC端
     */
    PC("1", "PC"),

    /**
     * 手机端
     */
    MOBILE("2", "手机");

    private final String code;
    private final String description;

    DeviceTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static DeviceTypeEnum getByCode(String code) {
        for (DeviceTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
}