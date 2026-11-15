package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 黑名单类型（契约 01 卷 §1.5 blacklist_type）。
 * 20261115-chenweihua：blacklist.type 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerBlacklistTypeEnum {

    BLACK("black", "黑名单"),
    GRAY("gray", "灰名单");

    private final String code;
    private final String label;

    PartnerBlacklistTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerBlacklistTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerBlacklistTypeEnum item : values()) {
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
