package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接认证状态（契约 05 卷 §5.1 / 附录 A.43，business.ts Certification）。
 * 20261116-chenweihua：active / expiring / expired。
 */
@Getter
public enum PartnerCertStatusEnum {

    ACTIVE("active", "有效"),
    EXPIRING("expiring", "临期"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerCertStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCertStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCertStatusEnum item : values()) {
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