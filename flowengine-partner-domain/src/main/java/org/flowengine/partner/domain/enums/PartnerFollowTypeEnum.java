package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 跟进方式（契约 01 卷 §1.5 partner_follow_type）。
 * 20261115-chenweihua：follow.followType 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerFollowTypeEnum {

    PHONE("phone", "电话"),
    VISIT("visit", "拜访"),
    ONLINE("online", "线上"),
    MEETING("meeting", "会议"),
    OTHER("other", "其他");

    private final String code;
    private final String label;

    PartnerFollowTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerFollowTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerFollowTypeEnum item : values()) {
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
