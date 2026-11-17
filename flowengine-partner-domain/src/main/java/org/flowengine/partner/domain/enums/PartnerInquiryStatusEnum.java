package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户询价状态（契约 05 卷 §5.6 专项族 portal，字典 inquiry_status）。
 * 20261116-chenweihua：真源 demo/portal.ts InquiryStatus / inquiryStatusLabel。
 * submitted 待报价 → quoted 已报价 → closed 已成交（接受报价闭环）；expired 已过期。
 */
@Getter
public enum PartnerInquiryStatusEnum {

    SUBMITTED("submitted", "待报价"),
    QUOTED("quoted", "已报价"),
    CLOSED("closed", "已成交"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerInquiryStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerInquiryStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerInquiryStatusEnum item : values()) {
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
        PartnerInquiryStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}