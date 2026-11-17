package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 终端报单状态（契约 03 卷 §3.6 partner_sellout_status，真源 demo/channel.ts SelloutStatus）。
 * 20261116-chenweihua：selloutOrder.status 取值收敛到此枚举；
 * 状态机 pending→shipped→received→returned，动作守卫只认前序态。
 */
@Getter
public enum PartnerSelloutStatusEnum {

    PENDING("pending", "待发货"),
    SHIPPED("shipped", "已发货"),
    RECEIVED("received", "已签收"),
    RETURNED("returned", "已退货");

    private final String code;
    private final String label;

    PartnerSelloutStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSelloutStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSelloutStatusEnum item : values()) {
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