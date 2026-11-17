package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 终端门店类型（契约 03 卷 §3.6 partner_store_type，真源 demo/channel.ts StoreType）。
 * 20261116-chenweihua：terminalStore.type 取值收敛到此枚举。
 */
@Getter
public enum PartnerStoreTypeEnum {

    FLAGSHIP("flagship", "旗舰店"),
    SPECIALTY("specialty", "专卖店"),
    HARDWARE("hardware", "五金超市"),
    CONVENIENCE("convenience", "便利店");

    private final String code;
    private final String label;

    PartnerStoreTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerStoreTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerStoreTypeEnum item : values()) {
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