package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 抵扣项类型（契约 02 卷 §2.4，真源 demo/settlement.ts DeductionType）。
 */
@Getter
public enum PartnerDeductionTypeEnum {

    REBATE("rebate", "返利抵扣"),
    WARRANTY("warranty", "质保金"),
    TAX("tax", "代扣税费");

    private final String code;
    private final String label;

    PartnerDeductionTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDeductionTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDeductionTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        PartnerDeductionTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}