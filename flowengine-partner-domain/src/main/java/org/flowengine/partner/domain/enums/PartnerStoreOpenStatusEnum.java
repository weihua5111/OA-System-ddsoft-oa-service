package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接简化门店状态（契约 03 卷 partner_store_open_status，附录 A.47 Store.status）。
 * 20261116-chenweihua：桥接 store 与专项 terminalStore 是两套形状，状态词汇不同
 * （open vs active），分枚举收敛避免混用。
 */
@Getter
public enum PartnerStoreOpenStatusEnum {

    OPEN("open", "营业中"),
    CLOSED("closed", "已闭店"),
    RENOVATING("renovating", "装修中");

    private final String code;
    private final String label;

    PartnerStoreOpenStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerStoreOpenStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerStoreOpenStatusEnum item : values()) {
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