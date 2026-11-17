package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 统一激励计算方式（契约 04 卷 §4.7 incentive_calc，demo 四值）。
 * 20261116-chenweihua：amount 按金额 / qty 按数量 / tier 按阶梯 / achievement 按达成率。
 */
@Getter
public enum PartnerIncentiveCalcEnum {

    AMOUNT("amount", "按金额"),
    QTY("qty", "按数量"),
    TIER("tier", "按阶梯"),
    ACHIEVEMENT("achievement", "按达成率");

    private final String code;
    private final String label;

    PartnerIncentiveCalcEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerIncentiveCalcEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerIncentiveCalcEnum item : values()) {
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
