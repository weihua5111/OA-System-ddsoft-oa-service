package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 统一激励政策类型（契约 04 卷 §4.7 incentive_type，附录 A.49 真源五值）。
 * 20261116-chenweihua：含 price_protection；与价盘族 PartnerPolicyTypeEnum 四值是两套资源形状，不混用。
 */
@Getter
public enum PartnerIncentiveTypeEnum {

    REBATE("rebate", "返利"),
    MDF("mdf", "MDF 市场基金"),
    SPIF("spif", "SPIF 单笔激励"),
    SHIP_DEBIT("ship_debit", "Ship&Debit"),
    PRICE_PROTECTION("price_protection", "价格保护");

    private final String code;
    private final String label;

    PartnerIncentiveTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerIncentiveTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerIncentiveTypeEnum item : values()) {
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
