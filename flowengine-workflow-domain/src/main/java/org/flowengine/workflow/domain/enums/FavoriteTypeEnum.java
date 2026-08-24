package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 收藏类型枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum FavoriteTypeEnum {

    PROCESS_DEF("PROCESS_DEF", "收藏流程定义"),
    PROCESS_INST("PROCESS_INST", "收藏流程实例");

    private final String code;
    private final String description;

    FavoriteTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static FavoriteTypeEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return PROCESS_INST;
        }
        for (FavoriteTypeEnum type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return PROCESS_INST;
    }
}
