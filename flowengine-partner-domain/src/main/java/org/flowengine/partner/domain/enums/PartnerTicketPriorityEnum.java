package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接工单优先级（契约 05 卷 §5.1 / 附录 A.29，business.ts Ticket）。
 * 20261116-chenweihua：high / medium / low。
 */
@Getter
public enum PartnerTicketPriorityEnum {

    HIGH("high", "高"),
    MEDIUM("medium", "中"),
    LOW("low", "低");

    private final String code;
    private final String label;

    PartnerTicketPriorityEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerTicketPriorityEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerTicketPriorityEnum item : values()) {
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