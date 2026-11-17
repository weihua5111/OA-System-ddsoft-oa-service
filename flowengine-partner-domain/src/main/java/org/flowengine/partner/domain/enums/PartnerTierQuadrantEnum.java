package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * Kraljic 分层象限（契约 01 卷 §1.5 partner_tier）。
 * 20261116-chenweihua：partnerTier.quadrant 取值收敛到此枚举，后端不得另立同义值。
 * label 逐字取 demo governance.ts quadrantLabel。
 */
@Getter
public enum PartnerTierQuadrantEnum {

    STRATEGIC("strategic", "战略伙伴"),
    LEVERAGE("leverage", "优选杠杆"),
    BOTTLENECK("bottleneck", "瓶颈保障"),
    ROUTINE("routine", "常规事务");

    private final String code;
    private final String label;

    PartnerTierQuadrantEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerTierQuadrantEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerTierQuadrantEnum item : values()) {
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
        PartnerTierQuadrantEnum item = of(code);
        return item == null ? code : item.label;
    }
}
