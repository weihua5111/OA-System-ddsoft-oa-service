package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 寻源策略（契约 02 卷 §2.2，真源 demo/sourcing.ts RfqStrategy）。
 * 单一来源 / 双源 / 多源。
 */
@Getter
public enum PartnerRfqStrategyEnum {

    SINGLE("single", "单一来源"),
    DUAL("dual", "双源供应"),
    MULTI("multi", "多源竞争");

    private final String code;
    private final String label;

    PartnerRfqStrategyEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRfqStrategyEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRfqStrategyEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }
}