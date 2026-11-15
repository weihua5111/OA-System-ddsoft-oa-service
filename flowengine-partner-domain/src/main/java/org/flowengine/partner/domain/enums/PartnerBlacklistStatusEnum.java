package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 黑名单生效状态（契约 01 卷 §1.5 blacklist_status）。
 * 20261115-chenweihua：blacklist.status 取值收敛到此枚举，后端不得另立同义值。
 * 同一伙伴至多一条 active 记录（部分唯一索引 uk_partner_blacklist_active 兜底）。
 */
@Getter
public enum PartnerBlacklistStatusEnum {

    ACTIVE("active", "生效中"),
    RELEASED("released", "已解除");

    private final String code;
    private final String label;

    PartnerBlacklistStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerBlacklistStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerBlacklistStatusEnum item : values()) {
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