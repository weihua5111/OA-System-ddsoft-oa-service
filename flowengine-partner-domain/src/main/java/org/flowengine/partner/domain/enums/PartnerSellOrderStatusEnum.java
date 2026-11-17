package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接销售订单状态（契约 03 卷 partner_sell_order_status，附录 A.39 SellOrder.status）。
 * 20261116-chenweihua：sellOrder.status 取值收敛到此枚举；§3.6 未列，按附录 A 补齐。
 */
@Getter
public enum PartnerSellOrderStatusEnum {

    PENDING("pending", "待确认"),
    CONFIRMED("confirmed", "已确认"),
    SHIPPED("shipped", "已发货"),
    RECEIVED("received", "已签收");

    private final String code;
    private final String label;

    PartnerSellOrderStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSellOrderStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSellOrderStatusEnum item : values()) {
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