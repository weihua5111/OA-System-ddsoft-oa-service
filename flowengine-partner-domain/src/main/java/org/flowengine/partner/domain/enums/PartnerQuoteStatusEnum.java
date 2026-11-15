package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 报价状态（契约 02 卷 §2.3，真源 demo/sourcing.ts QuoteStatus）。
 * quoted/shortlisted/awarded/rejected/expired。
 */
@Getter
public enum PartnerQuoteStatusEnum {

    QUOTED("quoted", "已报价"),
    SHORTLISTED("shortlisted", "入围"),
    AWARDED("awarded", "已授标"),
    REJECTED("rejected", "已淘汰"),
    EXPIRED("expired", "报价过期");

    private final String code;
    private final String label;

    PartnerQuoteStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQuoteStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQuoteStatusEnum item : values()) {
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