package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 价格变更字段（契约 03 卷 §3.6 partner_price_change_field）。
 * 20261116-chenweihua：四值含 standardPrice —— demo PriceChangeField 类型只有三值，
 * 但契约 §3.6 明确列 standardPrice 且 demo 层级投影代码预留了标准价位，按契约补齐；
 * 变更 standardPrice 时层级投影以新值替换标准价（demo 未覆盖的契约扩展，实现状态节注明）。
 */
@Getter
public enum PartnerPriceChangeFieldEnum {

    STANDARD_PRICE("standardPrice", "标准价"),
    CHANNEL_PRICE("channelPrice", "渠道价"),
    AUTH_PRICE("authPrice", "授权价"),
    PROMO_PRICE("promoPrice", "促销价");

    private final String code;
    private final String label;

    PartnerPriceChangeFieldEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPriceChangeFieldEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPriceChangeFieldEnum item : values()) {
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