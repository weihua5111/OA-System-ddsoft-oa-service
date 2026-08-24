package org.flowengine.workflow.domain.enums;

import lombok.Getter;

/**
 * 通知类型枚举
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Getter
public enum NotifyTypeEnum {

    IN_APP("IN_APP", "站内信"),
    SMS("SMS", "短信"),
    EMAIL("EMAIL", "邮件"),
    WECHAT("WECHAT", "微信"),
    ALL("ALL", "全部");

    private final String code;
    private final String description;

    NotifyTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static NotifyTypeEnum getByCode(String code) {
        if (code == null || code.isBlank()) {
            return IN_APP;
        }
        for (NotifyTypeEnum type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return IN_APP;
    }
}
