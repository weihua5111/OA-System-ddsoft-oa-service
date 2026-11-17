package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 门户资讯标签（契约 06 卷 §6.8，字典 tender_news_tag）。
 * 20261117-chenweihua：真源 demo/procurement-home.ts NEWS_TAG_LABEL。
 */
@Getter
public enum TenderNewsTagEnum {

    POLICY("policy", "政策动态"),
    PLATFORM("platform", "平台公告"),
    INDUSTRY("industry", "行业观察");

    private final String code;
    private final String label;

    TenderNewsTagEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderNewsTagEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderNewsTagEnum item : values()) {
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
        TenderNewsTagEnum item = of(code);
        return item == null ? code : item.label;
    }
}