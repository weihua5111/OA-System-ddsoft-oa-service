package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 联合营销活动类型（契约 04 卷 §4.7 campaign_type）。
 * 20261116-chenweihua：tcma 联合营销 / mdf_coop MDF 合作。
 */
@Getter
public enum PartnerCampaignTypeEnum {

    TCMA("tcma", "联合营销"),
    MDF_COOP("mdf_coop", "MDF 合作");

    private final String code;
    private final String label;

    PartnerCampaignTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCampaignTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCampaignTypeEnum item : values()) {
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
