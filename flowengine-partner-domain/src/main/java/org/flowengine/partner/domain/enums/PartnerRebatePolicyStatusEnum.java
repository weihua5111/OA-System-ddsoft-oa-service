package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接返利政策状态（契约 04 卷通用资源 rebatePolicy / 附录 A.37 RebatePolicy.status）。
 * 20261116-chenweihua：active 生效 / draft 草稿；§4.7 未列，按附录 A 补齐。
 */
@Getter
public enum PartnerRebatePolicyStatusEnum {

    ACTIVE("active", "生效"),
    DRAFT("draft", "草稿");

    private final String code;
    private final String label;

    PartnerRebatePolicyStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerRebatePolicyStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRebatePolicyStatusEnum item : values()) {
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
