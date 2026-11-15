package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 订单变更审批状态（契约 02 卷 §2.3，真源 demo/fulfillment.ts OrderChange.status）。
 */
@Getter
public enum PartnerOrderChangeStatusEnum {

    PENDING("pending", "待审批"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回");

    private final String code;
    private final String label;

    PartnerOrderChangeStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerOrderChangeStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerOrderChangeStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 状态中文标签（重复审批文案用），未知 code 原样返回 */
    public static String labelOf(String code) {
        PartnerOrderChangeStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
