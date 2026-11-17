package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 变更影响程度（契约 05 卷 §5.9 专项族 change，字典 change_impact）。
 * 20261116-chenweihua：真源 demo/change.ts ChangeImpact / changeImpactLabel。
 */
@Getter
public enum PartnerChangeImpactEnum {

    LOW("low", "低"),
    MEDIUM("medium", "中"),
    HIGH("high", "高");

    private final String code;
    private final String label;

    PartnerChangeImpactEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerChangeImpactEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerChangeImpactEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerChangeImpactEnum item = of(code);
        return item == null ? code : item.label;
    }
}