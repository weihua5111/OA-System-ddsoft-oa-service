package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 专项终端门店状态（契约 03 卷 partner_store_status，真源 demo/channel.ts StoreStatus）。
 * 20261116-chenweihua：契约 §3.6 写 normal/closed/renovating，但附录 A.100.4 引 demo 类型
 * 且 demo 全部动作以 active 判营业中 —— 按「语义以分卷+demo 为准」裁决取 active（漂移已在迁移 29 注明）。
 * 桥接简化门店（A.47 open/closed/renovating）另见 {@link PartnerStoreOpenStatusEnum}。
 */
@Getter
public enum PartnerStoreStatusEnum {

    ACTIVE("active", "营业中"),
    CLOSED("closed", "已闭店"),
    RENOVATING("renovating", "装修中");

    private final String code;
    private final String label;

    PartnerStoreStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerStoreStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerStoreStatusEnum item : values()) {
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