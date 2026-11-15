package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 伙伴来源（契约 01 卷 §1.5 partner_source）。
 * 20261115-chenweihua：admission.source 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerSourceEnum {

    MANUAL("manual", "手动"),
    IMPORT("import", "导入"),
    INVITE("invite", "邀请"),
    PORTAL("portal", "门户自助");

    private final String code;
    private final String label;

    PartnerSourceEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSourceEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSourceEnum item : values()) {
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
