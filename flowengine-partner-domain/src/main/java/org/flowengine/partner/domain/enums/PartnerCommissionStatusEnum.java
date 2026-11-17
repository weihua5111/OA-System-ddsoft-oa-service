package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接佣金状态（契约 05 卷 §5.1 / 附录 A.45，business.ts Commission）。
 * 20261116-chenweihua：calc / approved / paid。
 */
@Getter
public enum PartnerCommissionStatusEnum {

    CALC("calc", "待确认"),
    APPROVED("approved", "已批准"),
    PAID("paid", "已支付");

    private final String code;
    private final String label;

    PartnerCommissionStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCommissionStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCommissionStatusEnum item : values()) {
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