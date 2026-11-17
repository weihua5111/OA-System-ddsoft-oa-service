package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * QBR 评审状态（契约 01 卷 §1.3 qbrReview，demo QbrReview.status 逐字）。
 * 20261116-chenweihua：create 强制 draft；publish 置 published 无状态守卫（忠实 demo publishQbr）。
 */
@Getter
public enum PartnerQbrStatusEnum {

    DRAFT("draft", "草稿"),
    PUBLISHED("published", "已发布"),
    ARCHIVED("archived", "已归档");

    private final String code;
    private final String label;

    PartnerQbrStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQbrStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQbrStatusEnum item : values()) {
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
        PartnerQbrStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
