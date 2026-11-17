package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 联合营销活动状态（契约 04 卷 §4.7 campaign_status）。
 * 20261116-chenweihua：draft / running 进行中 / settled 已核销 / closed 已结束。
 */
@Getter
public enum PartnerCampaignStatusEnum {

    DRAFT("draft", "草稿"),
    RUNNING("running", "进行中"),
    SETTLED("settled", "已核销"),
    CLOSED("closed", "已结束");

    private final String code;
    private final String label;

    PartnerCampaignStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerCampaignStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerCampaignStatusEnum item : values()) {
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
