package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 兑现方式（契约 04 卷 §4.7 payout_type，计提/价保共用）。
 * 20261116-chenweihua：deduct 抵扣 / cash 付现；mdf 计提缺省 cash，其余缺省 deduct。
 */
@Getter
public enum PartnerPayoutTypeEnum {

    DEDUCT("deduct", "抵扣"),
    CASH("cash", "付现");

    private final String code;
    private final String label;

    PartnerPayoutTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPayoutTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPayoutTypeEnum item : values()) {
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
