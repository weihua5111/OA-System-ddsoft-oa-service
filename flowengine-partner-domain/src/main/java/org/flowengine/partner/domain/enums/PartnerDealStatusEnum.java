package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 免登录报备状态（契约 04 卷 §4.7 deal_status）。
 * 20261116-chenweihua：submitted 待受理 / accepted 已受理（保护期）/ rejected 已驳回（释放归因额度）。
 */
@Getter
public enum PartnerDealStatusEnum {

    SUBMITTED("submitted", "待受理"),
    ACCEPTED("accepted", "已受理"),
    REJECTED("rejected", "已驳回");

    private final String code;
    private final String label;

    PartnerDealStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDealStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDealStatusEnum item : values()) {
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
