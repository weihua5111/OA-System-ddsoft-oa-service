package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 记分卡五个维度（契约 05 卷 §5.3 / 附录 A.100.10，performance.ts SCORECARD_DIMENSIONS）。
 * 20261116-chenweihua：quality / delivery / cost / service / compliance；
 * 契约 §5.11 枚举表 scorecard_dimension 漏列 compliance，按 demo 五维补齐。
 * 枚举声明序即校验序与默认权重序。
 */
@Getter
public enum PartnerScorecardDimensionEnum {

    QUALITY("quality", "质量"),
    DELIVERY("delivery", "交付"),
    COST("cost", "成本"),
    SERVICE("service", "服务"),
    COMPLIANCE("compliance", "合规");

    private final String code;
    private final String label;

    PartnerScorecardDimensionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerScorecardDimensionEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerScorecardDimensionEnum item : values()) {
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
