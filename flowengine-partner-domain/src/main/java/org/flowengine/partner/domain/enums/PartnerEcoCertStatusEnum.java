package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 生态认证状态（契约 05 卷 §5.2 / 附录 A.100.9，opportunity.ts CertStatus）。
 * 20261116-chenweihua：active / expired / suspended；
 * 与桥接认证快照 PartnerCertStatusEnum（active/expiring/expired）是两套枚举，不复用。
 */
@Getter
public enum PartnerEcoCertStatusEnum {

    ACTIVE("active", "生效中"),
    EXPIRED("expired", "已过期"),
    SUSPENDED("suspended", "已暂停");

    private final String code;
    private final String label;

    PartnerEcoCertStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerEcoCertStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerEcoCertStatusEnum item : values()) {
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
