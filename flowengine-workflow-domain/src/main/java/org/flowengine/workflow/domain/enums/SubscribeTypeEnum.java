package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 订阅类型枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum SubscribeTypeEnum {

    PROCESS_DEF("PROCESS_DEF", "按流程定义订阅"),
    PROCESS_INST("PROCESS_INST", "按流程实例订阅");

    private final String code;
    private final String description;

    SubscribeTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static SubscribeTypeEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return PROCESS_INST;
        }
        for (SubscribeTypeEnum type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return PROCESS_INST;
    }
}
