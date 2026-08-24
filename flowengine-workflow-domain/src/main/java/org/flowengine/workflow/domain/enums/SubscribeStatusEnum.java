package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 订阅状态枚举
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum SubscribeStatusEnum {

    ACTIVE("ACTIVE", "有效"),
    INACTIVE("INACTIVE", "已取消");

    private final String code;
    private final String description;

    SubscribeStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static SubscribeStatusEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return ACTIVE;
        }
        for (SubscribeStatusEnum status : values()) {
            if (status.code.equalsIgnoreCase(code)) {
                return status;
            }
        }
        return ACTIVE;
    }
}
