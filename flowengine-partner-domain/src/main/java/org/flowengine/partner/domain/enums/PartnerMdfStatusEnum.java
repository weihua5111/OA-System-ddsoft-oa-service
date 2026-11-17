package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 桥接 MDF 申请状态（契约 04 卷通用资源 mdf / 附录 A.42 Mdf.status）。
 * 20261116-chenweihua：apply 申请中 / approved 已批准 / executed 已执行 / reimbursed 已核销；§4.7 未列补齐。
 */
@Getter
public enum PartnerMdfStatusEnum {

    APPLY("apply", "申请中"),
    APPROVED("approved", "已批准"),
    EXECUTED("executed", "已执行"),
    REIMBURSED("reimbursed", "已核销");

    private final String code;
    private final String label;

    PartnerMdfStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerMdfStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerMdfStatusEnum item : values()) {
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
