package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 价格保护状态（契约 04 卷 §4.7 protection_status）。
 * 20261116-chenweihua：draft / submitted 待审批 / approved 已批准 / settled 已兑付 / rejected 已驳回。
 */
@Getter
public enum PartnerProtectionStatusEnum {

    DRAFT("draft", "草稿"),
    SUBMITTED("submitted", "待审批"),
    APPROVED("approved", "已批准"),
    SETTLED("settled", "已兑付"),
    REJECTED("rejected", "已驳回");

    private final String code;
    private final String label;

    PartnerProtectionStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerProtectionStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerProtectionStatusEnum item : values()) {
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
