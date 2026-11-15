package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 采购退货单状态（契约 02 卷 §2.1 通用资源 returnOrder，真源 demo/srm-schema.ts retStatus）。
 * 申请 → 已审批 → 已退款（retWf：apply→approved→refunded）。
 */
@Getter
public enum PartnerReturnOrderStatusEnum {

    APPLY("apply", "申请"),
    APPROVED("approved", "已审批"),
    REFUNDED("refunded", "已退款");

    private final String code;
    private final String label;

    PartnerReturnOrderStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerReturnOrderStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerReturnOrderStatusEnum item : values()) {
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
        PartnerReturnOrderStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}