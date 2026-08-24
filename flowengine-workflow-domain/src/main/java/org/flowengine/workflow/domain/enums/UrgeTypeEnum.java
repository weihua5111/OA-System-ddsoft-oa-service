package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 催办类型枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum UrgeTypeEnum {

    SINGLE("SINGLE", "单独催办一人"),
    ALL("ALL", "催办全部待办人");

    private final String code;
    private final String description;

    UrgeTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static UrgeTypeEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return SINGLE;
        }
        for (UrgeTypeEnum type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return SINGLE;
    }
}
