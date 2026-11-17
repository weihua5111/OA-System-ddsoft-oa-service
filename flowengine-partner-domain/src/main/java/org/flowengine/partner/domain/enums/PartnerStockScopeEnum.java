package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 价保适用库存范围（契约 04 卷 §4.7 stock_scope）。
 * 20261116-chenweihua：batch 批次 / sku 单品 / channel 渠道。
 */
@Getter
public enum PartnerStockScopeEnum {

    BATCH("batch", "批次"),
    SKU("sku", "单品"),
    CHANNEL("channel", "渠道");

    private final String code;
    private final String label;

    PartnerStockScopeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerStockScopeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerStockScopeEnum item : values()) {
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
