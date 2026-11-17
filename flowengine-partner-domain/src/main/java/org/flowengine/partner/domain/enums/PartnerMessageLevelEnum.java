package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 站内信级别（契约 05 卷 §5.9 专项族 notify，字典 message_level）。
 * 20261116-chenweihua：真源 demo/notify.ts MessageLevel / messageLevelLabel。
 */
@Getter
public enum PartnerMessageLevelEnum {

    NORMAL("normal", "普通"),
    IMPORTANT("important", "重要"),
    URGENT("urgent", "紧急");

    private final String code;
    private final String label;

    PartnerMessageLevelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerMessageLevelEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerMessageLevelEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerMessageLevelEnum item = of(code);
        return item == null ? code : item.label;
    }
}