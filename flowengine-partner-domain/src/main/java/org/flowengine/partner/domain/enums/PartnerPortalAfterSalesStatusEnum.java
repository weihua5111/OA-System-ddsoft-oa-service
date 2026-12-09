package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户售后状态（表 fe_partner_portal_after_sales.status，字典 after_sales_status）。
 * 真源 oa-web demo/portal-aftersales.ts 的 AfterSalesStatus / afterSalesStatusLabel。
 * submitted 待处理 → approved 已受理 → done 已完结；rejected 已驳回；cancelled 已撤销（仅待处理可撤销）。
 * submitted / approved 属「未完结」，同一订单存在未完结售后单时不允许再次申请。
 */
@Getter
public enum PartnerPortalAfterSalesStatusEnum {

    SUBMITTED("submitted", "待处理"),
    APPROVED("approved", "已受理"),
    REJECTED("rejected", "已驳回"),
    DONE("done", "已完结"),
    CANCELLED("cancelled", "已撤销");

    private final String code;
    private final String label;

    PartnerPortalAfterSalesStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerPortalAfterSalesStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPortalAfterSalesStatusEnum item : values()) {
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
        PartnerPortalAfterSalesStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 是否未完结（submitted / approved）：存在即不允许对同一订单再次申请 */
    public static boolean isOpen(String code) {
        return SUBMITTED.code.equals(code) || APPROVED.code.equals(code);
    }
}
