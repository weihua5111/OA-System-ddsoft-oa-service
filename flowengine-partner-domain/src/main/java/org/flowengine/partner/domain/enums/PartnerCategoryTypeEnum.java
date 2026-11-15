package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 分类树类型（契约 01 卷 §1.5 partner_category_type）。
 * 20261115-chenweihua：采购品类 / 渠道类型双树，category.type 取值收敛到此枚举。
 */
@Getter
public enum PartnerCategoryTypeEnum {

    PURCHASE("purchase", "采购品类"),
    CHANNEL("channel", "渠道类型");

    private final String code;
    private final String label;

    PartnerCategoryTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCategoryTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCategoryTypeEnum item : values()) {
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