package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 项目五分类（契约 06 卷 §6.2，字典 tender_category）。
 * 20261117-chenweihua：真源 demo/procurement.ts projectCategoryLabel。
 */
@Getter
public enum TenderCategoryEnum {

    GOODS_OPERATING("goods_operating", "经营货物"),
    SERVICE_OPERATING("service_operating", "经营服务"),
    GOODS_ENGINEERING("goods_engineering", "工程货物"),
    SERVICE_ENGINEERING("service_engineering", "工程服务"),
    CONSTRUCTION_ENGINEERING("construction_engineering", "工程施工");

    private final String code;
    private final String label;

    TenderCategoryEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderCategoryEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        TenderCategoryEnum item = of(code);
        return item == null ? code : item.label;
    }
}