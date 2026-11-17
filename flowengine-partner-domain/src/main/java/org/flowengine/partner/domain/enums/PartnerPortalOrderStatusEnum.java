package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户订单状态（契约 05 卷 §5.6 专项族 portal，字典 portal_order_status）。
 * 20261116-chenweihua：真源 demo/portal.ts PortalOrderStatus / orderStatusLabel。
 * 命名避让人：04 卷履约订单已占用 PartnerOrderStatusEnum，门户订单专项用 PartnerPortalOrderStatusEnum。
 * draft 草稿 → submitted 待确认 → confirmed 已确认 → shipped 已发货 → received 已收货；cancelled 已取消。
 * confirmed/shipped 由平台渠道/履约侧落，门户自助只做 submit/cancel/confirm-receive。
 */
@Getter
public enum PartnerPortalOrderStatusEnum {

    DRAFT("draft", "草稿"),
    SUBMITTED("submitted", "待确认"),
    CONFIRMED("confirmed", "已确认"),
    SHIPPED("shipped", "已发货"),
    RECEIVED("received", "已收货"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerPortalOrderStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerPortalOrderStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPortalOrderStatusEnum item : values()) {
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
        PartnerPortalOrderStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}