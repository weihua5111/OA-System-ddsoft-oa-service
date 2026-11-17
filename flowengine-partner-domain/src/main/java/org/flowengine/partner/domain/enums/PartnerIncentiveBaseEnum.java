package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 统一激励计提基准（契约 04 卷 §4.7 incentive_base）。
 * 20261116-chenweihua：sell_out＝契约 sell-through 动销，create 缺省。
 */
@Getter
public enum PartnerIncentiveBaseEnum {

    SELL_IN("sell_in", "按进货（sell-in）"),
    SELL_OUT("sell_out", "按动销（sell-out）");

    private final String code;
    private final String label;

    PartnerIncentiveBaseEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerIncentiveBaseEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerIncentiveBaseEnum item : values()) {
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
