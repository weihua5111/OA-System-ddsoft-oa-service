package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 授权续期申请状态（契约 03 卷 §3.6 partner_renewal_status，真源 demo/authorization.ts RenewalStatus）。
 * 20261116-chenweihua：renewal.status 取值收敛到此枚举。
 */
@Getter
public enum PartnerRenewalStatusEnum {

    PENDING("pending", "待审批"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回");

    private final String code;
    private final String label;

    PartnerRenewalStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRenewalStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRenewalStatusEnum item : values()) {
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