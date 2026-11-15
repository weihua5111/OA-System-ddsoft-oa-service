package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 伙伴等级（契约 01 卷 §1.5 partner_grade，A~E，按角色独立评级）。
 */
@Getter
public enum PartnerGradeEnum {

    A("A", "A 级"),
    B("B", "B 级"),
    C("C", "C 级"),
    D("D", "D 级"),
    E("E", "E 级");

    private final String code;
    private final String label;

    PartnerGradeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerGradeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerGradeEnum item : values()) {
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