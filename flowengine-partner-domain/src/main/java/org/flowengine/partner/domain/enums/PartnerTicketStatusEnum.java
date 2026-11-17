package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接工单状态（契约 05 卷 §5.1 / 附录 A.29，business.ts Ticket）。
 * 20261116-chenweihua：open / assigned / resolved（与专项 SLA 工单状态机是两套形状）。
 */
@Getter
public enum PartnerTicketStatusEnum {

    OPEN("open", "待处理"),
    ASSIGNED("assigned", "已指派"),
    RESOLVED("resolved", "已解决");

    private final String code;
    private final String label;

    PartnerTicketStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerTicketStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerTicketStatusEnum item : values()) {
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