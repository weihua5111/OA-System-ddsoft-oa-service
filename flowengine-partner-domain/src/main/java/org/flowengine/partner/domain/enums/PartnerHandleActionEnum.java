package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 发票处理留痕动作（契约 02 卷 §2.4，真源 demo/settlement.ts HandleAction = DiffAction | 'match'）。
 * 三单匹配也留痕，用于对账及时率。
 */
@Getter
public enum PartnerHandleActionEnum {

    MATCH("match", "三单匹配"),
    SUPPLEMENT("supplement", "补票"),
    RETURN("return", "退票"),
    POST("post", "差异挂账");

    private final String code;
    private final String label;

    PartnerHandleActionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerHandleActionEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerHandleActionEnum item : values()) {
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
        PartnerHandleActionEnum item = of(code);
        return item == null ? code : item.label;
    }
}