package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 计提兑现状态（契约 04 卷 §4.7 accrual_payout_status）。
 * 20261116-chenweihua：accrued 已计提 / confirmed 伙伴已确认 / paid 已付款 / deducted 已抵扣。
 */
@Getter
public enum PartnerAccrualPayoutStatusEnum {

    ACCRUED("accrued", "已计提"),
    CONFIRMED("confirmed", "伙伴已确认"),
    PAID("paid", "已付款"),
    DEDUCTED("deducted", "已抵扣");

    private final String code;
    private final String label;

    PartnerAccrualPayoutStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerAccrualPayoutStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAccrualPayoutStatusEnum item : values()) {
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
