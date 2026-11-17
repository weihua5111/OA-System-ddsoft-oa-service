package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 采购方式（契约 06 卷 §6.2，字典 tender_method）。
 * 20261117-chenweihua：真源 demo/procurement.ts procureMethodLabel。
 * 招标方式集 = public_tender / invited_tender（招标覆盖率口径）。
 */
@Getter
public enum TenderMethodEnum {

    PUBLIC_TENDER("public_tender", "公开招标"),
    INVITED_TENDER("invited_tender", "邀请招标"),
    COMPETITIVE_NEGOTIATION("competitive_negotiation", "竞争性谈判"),
    SINGLE_SOURCE("single_source", "单一来源"),
    INQUIRY("inquiry", "询比价");

    private final String code;
    private final String label;

    TenderMethodEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderMethodEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderMethodEnum item : values()) {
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
        TenderMethodEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 是否招标方式（公开/邀请），招标覆盖率分子口径 */
    public static boolean isTender(String code) {
        return PUBLIC_TENDER.code.equals(code) || INVITED_TENDER.code.equals(code);
    }
}