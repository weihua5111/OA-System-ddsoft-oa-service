package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 授信台账状态（契约 03 卷 partner_credit_status，附录 A.35 Credit.status）。
 * 20261116-chenweihua：桥接 credit.status 取值收敛到此枚举；§3.6 未列，按附录 A 补齐。
 */
@Getter
public enum PartnerCreditStatusEnum {

    NORMAL("normal", "正常"),
    WARNING("warning", "预警"),
    BLOCKED("blocked", "冻结");

    private final String code;
    private final String label;

    PartnerCreditStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCreditStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCreditStatusEnum item : values()) {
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