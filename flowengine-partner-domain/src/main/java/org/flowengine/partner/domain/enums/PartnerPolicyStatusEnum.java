package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 返利政策状态（契约 03 卷 partner_policy_status，附录 A.100.6 RebatePolicy.status）。
 * 20261116-chenweihua：priceRebatePolicy.status 取值收敛到此枚举；绑定政策只认 active。
 */
@Getter
public enum PartnerPolicyStatusEnum {

    ACTIVE("active", "生效中"),
    DRAFT("draft", "草稿"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerPolicyStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPolicyStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPolicyStatusEnum item : values()) {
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