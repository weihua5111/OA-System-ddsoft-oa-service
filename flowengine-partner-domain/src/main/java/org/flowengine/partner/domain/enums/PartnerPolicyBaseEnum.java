package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 返利政策计提基数（契约 03 卷 §3.6 partner_policy_base，真源 demo/pricebook.ts PolicyBase）。
 * 20261116-chenweihua：priceRebatePolicy.base 取值收敛到此枚举。
 */
@Getter
public enum PartnerPolicyBaseEnum {

    SELL_IN("sell_in", "按进货（sell-in）"),
    SELL_OUT("sell_out", "按动销（sell-out）");

    private final String code;
    private final String label;

    PartnerPolicyBaseEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPolicyBaseEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPolicyBaseEnum item : values()) {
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