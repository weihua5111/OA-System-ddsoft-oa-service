package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 统一激励政策状态（契约 04 卷 §4.7 incentive_policy_status，四值含 paused）。
 * 20261116-chenweihua：与价盘族 PartnerPolicyStatusEnum 三值是两套资源形状；仅 active 可执行计提。
 */
@Getter
public enum PartnerIncentivePolicyStatusEnum {

    DRAFT("draft", "草稿"),
    ACTIVE("active", "生效中"),
    PAUSED("paused", "已暂停"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerIncentivePolicyStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerIncentivePolicyStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerIncentivePolicyStatusEnum item : values()) {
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
