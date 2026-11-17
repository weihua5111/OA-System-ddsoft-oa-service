package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 生态认证等级（契约 05 卷 §5.2 / 附录 A.100.9，opportunity.ts CertLevel）。
 * 20261116-chenweihua：registered / certified / gold / strategic。
 */
@Getter
public enum PartnerCertLevelEnum {

    REGISTERED("registered", "注册伙伴"),
    CERTIFIED("certified", "认证伙伴"),
    GOLD("gold", "金牌伙伴"),
    STRATEGIC("strategic", "战略伙伴");

    private final String code;
    private final String label;

    PartnerCertLevelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCertLevelEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCertLevelEnum item : values()) {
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
