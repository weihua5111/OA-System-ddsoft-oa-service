package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 报备来源渠道（契约 04 卷 §4.7 deal_source）。
 * 20261116-chenweihua：email 邮件 / link 链接 / im 即时通讯。
 */
@Getter
public enum PartnerDealSourceEnum {

    EMAIL("email", "邮件"),
    LINK("link", "链接"),
    IM("im", "即时通讯");

    private final String code;
    private final String label;

    PartnerDealSourceEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDealSourceEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDealSourceEnum item : values()) {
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
