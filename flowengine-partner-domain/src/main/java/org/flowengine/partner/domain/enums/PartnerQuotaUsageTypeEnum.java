package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 配额流水类型（契约 04 卷 §4.7 quota_usage_type）。
 * 20261116-chenweihua：occupy 占用 / release 释放；只追加，usedAmount 由流水回写。
 */
@Getter
public enum PartnerQuotaUsageTypeEnum {

    OCCUPY("occupy", "占用"),
    RELEASE("release", "释放");

    private final String code;
    private final String label;

    PartnerQuotaUsageTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQuotaUsageTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQuotaUsageTypeEnum item : values()) {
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
