package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 收藏状态枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum FavoriteStatusEnum {

    ACTIVE("ACTIVE", "有效"),
    REMOVED("REMOVED", "已移除");

    private final String code;
    private final String description;

    FavoriteStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static FavoriteStatusEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return ACTIVE;
        }
        for (FavoriteStatusEnum status : values()) {
            if (status.code.equalsIgnoreCase(code)) {
                return status;
            }
        }
        return ACTIVE;
    }
}
