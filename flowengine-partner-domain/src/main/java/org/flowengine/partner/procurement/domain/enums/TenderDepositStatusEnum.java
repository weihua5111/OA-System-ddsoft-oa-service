package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 保证金状态（契约 06 卷 §6.2，字典 tender_deposit_status）。
 * 20261117-chenweihua：真源 demo/procurement.ts depositStatusLabel。
 * unpaid→paid→verified→refunded；forfeited 没收旁路。
 */
@Getter
public enum TenderDepositStatusEnum {

    UNPAID("unpaid", "未缴纳"),
    PAID("paid", "已缴纳"),
    VERIFIED("verified", "已核验"),
    REFUNDED("refunded", "已退还"),
    FORFEITED("forfeited", "已没收");

    private final String code;
    private final String label;

    TenderDepositStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderDepositStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderDepositStatusEnum item : values()) {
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
        TenderDepositStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}