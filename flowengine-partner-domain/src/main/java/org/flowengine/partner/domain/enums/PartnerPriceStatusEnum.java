package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 价盘状态（契约 03 卷 §3.6 partner_price_status，真源 demo/pricebook.ts PriceStatus）。
 * 20261116-chenweihua：priceItem.status 取值收敛到此枚举；草稿→启用（须绑政策且未过期）。
 */
@Getter
public enum PartnerPriceStatusEnum {

    DRAFT("draft", "草稿"),
    ACTIVE("active", "生效中"),
    EXPIRED("expired", "已失效");

    private final String code;
    private final String label;

    PartnerPriceStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPriceStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPriceStatusEnum item : values()) {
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