package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 评标办法（契约 06 卷 §6.2，字典 tender_eval_method）。
 * 20261117-chenweihua：真源 demo/procurement.ts evalMethodLabel / weightsOf。
 */
@Getter
public enum TenderEvalMethodEnum {

    EVALUATED_LOWEST("evaluated_lowest", "经评审的最低投标价法"),
    COMPREHENSIVE("comprehensive", "综合评分法"),
    LOWEST_PRICE("lowest_price", "最低价法");

    private final String code;
    private final String label;

    TenderEvalMethodEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderEvalMethodEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderEvalMethodEnum item : values()) {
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
        TenderEvalMethodEnum item = of(code);
        return item == null ? code : item.label;
    }
}