package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 渠道违规处理状态（契约 03 卷 partner_violation_status，附录 A.41 Violation.status）。
 * 20261116-chenweihua：violation.status 取值收敛到此枚举；§3.6 未列，按附录 A 补齐。
 */
@Getter
public enum PartnerViolationStatusEnum {

    OPEN("open", "稽查中"),
    APPEAL("appeal", "申诉中"),
    PENALIZED("penalized", "已处罚");

    private final String code;
    private final String label;

    PartnerViolationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerViolationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerViolationStatusEnum item : values()) {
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