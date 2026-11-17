package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 服务工单优先级（契约 05 卷 §5.4 / 附录 A.100.11，service.ts TicketPriority）。
 * 20261116-chenweihua：四值（比桥接工单多 urgent）；驱动 SLA 响应/解决时限，
 * create 防御性枚举校验（§5.13），时限常量见 ServiceCalc。
 */
@Getter
public enum PartnerServiceTicketPriorityEnum {

    URGENT("urgent", "紧急"),
    HIGH("high", "高"),
    MEDIUM("medium", "中"),
    LOW("low", "低");

    private final String code;
    private final String label;

    PartnerServiceTicketPriorityEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerServiceTicketPriorityEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerServiceTicketPriorityEnum item : values()) {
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
        PartnerServiceTicketPriorityEnum item = of(code);
        return item == null ? code : item.label;
    }
}