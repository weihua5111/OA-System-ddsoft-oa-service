package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接返利结算状态（契约 04 卷通用资源 rebateSettlement / 附录 A.38 RebateSettlement.status）。
 * 20261116-chenweihua：calc 待确认 / confirmed 已确认 / paid 已付款；§4.7 未列，按附录 A 补齐。
 */
@Getter
public enum PartnerRebateSettlementStatusEnum {

    CALC("calc", "待确认"),
    CONFIRMED("confirmed", "已确认"),
    PAID("paid", "已付款");

    private final String code;
    private final String label;

    PartnerRebateSettlementStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRebateSettlementStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRebateSettlementStatusEnum item : values()) {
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
