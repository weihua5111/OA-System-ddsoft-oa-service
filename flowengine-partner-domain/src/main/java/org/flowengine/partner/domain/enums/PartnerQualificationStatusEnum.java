package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 资质证照状态（契约 01 卷 §1.5 qualification_status）。
 * 20261115-chenweihua：qualification.status 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerQualificationStatusEnum {

    VALID("valid", "有效"),
    EXPIRING("expiring", "临期"),
    EXPIRED("expired", "已过期"),
    REVOKED("revoked", "已吊销");

    private final String code;
    private final String label;

    PartnerQualificationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQualificationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQualificationStatusEnum item : values()) {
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
