package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 报备归因类型（契约 04 卷 §4.7 deal_attribution）。
 * 20261116-chenweihua：sourced 伙伴带来 / influenced 伙伴协助。
 */
@Getter
public enum PartnerDealAttributionEnum {

    SOURCED("sourced", "伙伴带来"),
    INFLUENCED("influenced", "伙伴协助");

    private final String code;
    private final String label;

    PartnerDealAttributionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDealAttributionEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDealAttributionEnum item : values()) {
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
