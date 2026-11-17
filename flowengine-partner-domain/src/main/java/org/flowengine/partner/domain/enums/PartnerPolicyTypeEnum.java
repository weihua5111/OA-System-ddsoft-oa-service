package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 返利政策类型（契约 03 卷 §3.6 partner_policy_type，真源 demo/pricebook.ts PolicyType）。
 * 20261116-chenweihua：priceRebatePolicy.type 取值收敛到此枚举。
 */
@Getter
public enum PartnerPolicyTypeEnum {

    REBATE("rebate", "返利"),
    SPIF("spif", "SPIF 单笔激励"),
    SHIP_DEBIT("ship_debit", "Ship&Debit");

    private final String code;
    private final String label;

    PartnerPolicyTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPolicyTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPolicyTypeEnum item : values()) {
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