package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 承接方案分类（契约 05 卷 §5.8 专项族 exit，字典 successor_category）。
 * 20261116-chenweihua：真源 demo/exit.ts SuccessorCategory / successorCategoryLabel。
 */
@Getter
public enum PartnerSuccessorCategoryEnum {

    REGION("region", "区域承接"),
    PRODUCT("product", "产品线承接"),
    CUSTOMER("customer", "客户群承接"),
    SERVICE("service", "服务承接");

    private final String code;
    private final String label;

    PartnerSuccessorCategoryEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerSuccessorCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSuccessorCategoryEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerSuccessorCategoryEnum item = of(code);
        return item == null ? code : item.label;
    }
}