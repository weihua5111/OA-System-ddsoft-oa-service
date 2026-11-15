package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 付款方式（契约 02 卷 §2.4，真源 demo/settlement.ts PaymentMethod）。
 */
@Getter
public enum PartnerPaymentMethodEnum {

    CASH("cash", "现金"),
    NOTE("note", "银行承兑汇票");

    private final String code;
    private final String label;

    PartnerPaymentMethodEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPaymentMethodEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPaymentMethodEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        PartnerPaymentMethodEnum item = of(code);
        return item == null ? code : item.label;
    }
}