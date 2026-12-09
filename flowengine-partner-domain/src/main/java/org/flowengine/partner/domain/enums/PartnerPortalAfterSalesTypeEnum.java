package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户售后类型（表 fe_partner_portal_after_sales.type，字典 after_sales_type）。
 * 真源 oa-web demo/portal-aftersales.ts 的 AfterSalesType / afterSalesTypeLabel。
 * 命名避让：采购侧退货类型无枚举（自由 varchar），门户售后专项用 PartnerPortalAfterSalesTypeEnum。
 */
@Getter
public enum PartnerPortalAfterSalesTypeEnum {

    RETURN("return", "退货"),
    EXCHANGE("exchange", "换货"),
    CLAIM("claim", "索赔");

    private final String code;
    private final String label;

    PartnerPortalAfterSalesTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerPortalAfterSalesTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPortalAfterSalesTypeEnum item : values()) {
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
        PartnerPortalAfterSalesTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}
