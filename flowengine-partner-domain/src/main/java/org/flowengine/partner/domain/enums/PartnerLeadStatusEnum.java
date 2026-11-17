package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 线索状态（契约 05 卷 §5.2 / 附录 A.100.9，opportunity.ts LeadStatus）。
 * 20261116-chenweihua：new / following / converted / invalid 四值从 demo；
 * 契约 §5.11 枚举表漏列 invalid，按 demo 补齐（见 §5.13）。
 */
@Getter
public enum PartnerLeadStatusEnum {

    NEW("new", "新建"),
    FOLLOWING("following", "跟进中"),
    CONVERTED("converted", "已转化"),
    INVALID("invalid", "无效");

    private final String code;
    private final String label;

    PartnerLeadStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerLeadStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerLeadStatusEnum item : values()) {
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
