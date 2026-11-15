package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 质检结论（契约 02 卷 §2.3，真源 demo/fulfillment.ts QualityCheck.result）。
 *
 * <p>fail 且不让步接收 → ASN 自动拒收；让步接收必须留理由。
 */
@Getter
public enum PartnerQcResultEnum {

    PASS("pass", "合格"),
    CONDITIONAL("conditional", "有条件合格"),
    FAIL("fail", "不合格");

    private final String code;
    private final String label;

    PartnerQcResultEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQcResultEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQcResultEnum item : values()) {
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
