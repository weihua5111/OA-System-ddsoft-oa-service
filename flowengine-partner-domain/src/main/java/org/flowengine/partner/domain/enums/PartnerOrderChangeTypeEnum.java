package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 订单变更类型（契约 02 卷 §2.3，真源 demo/fulfillment.ts OrderChange.type）。
 *
 * <p>qty/price 审批通过后回写订单首行并重算总额，delivery 回写承诺交期。
 */
@Getter
public enum PartnerOrderChangeTypeEnum {

    QTY("qty", "数量变更"),
    PRICE("price", "价格变更"),
    DELIVERY("delivery", "交期变更");

    private final String code;
    private final String label;

    PartnerOrderChangeTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerOrderChangeTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerOrderChangeTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 类型中文标签（变更文案用），未知 code 原样返回 */
    public static String labelOf(String code) {
        PartnerOrderChangeTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}
