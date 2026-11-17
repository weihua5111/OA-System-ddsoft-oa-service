package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 提货配额状态（契约 04 卷 §4.7 quota_status）。
 * 20261116-chenweihua：active 生效 / frozen 冻结 / expired 过期 / closed 结束。
 */
@Getter
public enum PartnerQuotaStatusEnum {

    ACTIVE("active", "生效"),
    FROZEN("frozen", "冻结"),
    EXPIRED("expired", "过期"),
    CLOSED("closed", "结束");

    private final String code;
    private final String label;

    PartnerQuotaStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQuotaStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQuotaStatusEnum item : values()) {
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
