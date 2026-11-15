package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 差异处理动作（契约 02 卷 §2.4，真源 demo/settlement.ts DiffAction）。
 * 补票（挂账并挂起付款）/ 退票（退回供应商）/ 差异挂账（允许付款）。
 */
@Getter
public enum PartnerDiffActionEnum {

    SUPPLEMENT("supplement", "补票（挂账并挂起付款）"),
    RETURN("return", "退票（退回供应商）"),
    POST("post", "差异挂账（允许付款）");

    private final String code;
    private final String label;

    PartnerDiffActionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerDiffActionEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerDiffActionEnum item : values()) {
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
        PartnerDiffActionEnum item = of(code);
        return item == null ? code : item.label;
    }
}