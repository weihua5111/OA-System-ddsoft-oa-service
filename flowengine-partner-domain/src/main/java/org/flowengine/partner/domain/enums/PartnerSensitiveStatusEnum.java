package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 敏感变更状态（契约 01 卷 §1.5 sensitive_change_status）。
 * 20261116-chenweihua：v1.1 修正 —— 以前端 SensitiveChangeStatus 五值为准，
 * cooling=冷静期、effective=已生效；approved 为保留值（现行演示流从 pending 直达 cooling），
 * 后端不得另立同义值。label 逐字取 demo governance.ts sensitiveStatusLabel。
 */
@Getter
public enum PartnerSensitiveStatusEnum {

    PENDING("pending", "待复核"),
    APPROVED("approved", "已批准"),
    COOLING("cooling", "冷静期中"),
    REJECTED("rejected", "已驳回"),
    EFFECTIVE("effective", "已生效");

    private final String code;
    private final String label;

    PartnerSensitiveStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSensitiveStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSensitiveStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerSensitiveStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
