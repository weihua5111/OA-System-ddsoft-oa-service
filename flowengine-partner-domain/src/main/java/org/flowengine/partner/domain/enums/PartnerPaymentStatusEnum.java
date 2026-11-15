package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 付款申请状态（契约 02 卷 §2.4，真源 demo/settlement.ts PaymentStatus）。
 * 审批中 → 已批准 → 已付款。
 */
@Getter
public enum PartnerPaymentStatusEnum {

    APPROVING("approving", "审批中"),
    APPROVED("approved", "已批准"),
    PAID("paid", "已付款");

    private final String code;
    private final String label;

    PartnerPaymentStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPaymentStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPaymentStatusEnum item : values()) {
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
        PartnerPaymentStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}