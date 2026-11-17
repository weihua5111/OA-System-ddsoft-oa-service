package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 授权等级（契约 03 卷 §3.6 partner_auth_grade，真源 demo/authorization.ts AuthGrade）。
 * 20261116-chenweihua：authorization.grade 取值收敛到此枚举，后端不得另立同义值。
 */
@Getter
public enum PartnerAuthGradeEnum {

    EXCLUSIVE("exclusive", "独家经销"),
    REGIONAL("regional", "区域经销"),
    DEALER("dealer", "授权经销商");

    private final String code;
    private final String label;

    PartnerAuthGradeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerAuthGradeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAuthGradeEnum item : values()) {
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