package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 门户资质状态（契约 05 卷 §5.6 专项族 portal，字典 qual_status）。
 * 20261116-chenweihua：真源 demo/portal.ts QualStatus / qualStatusLabel。
 * pending 审核中 → approved 已通过 / rejected 已驳回（驳回可重提回 pending）；expired 已过期。
 */
@Getter
public enum PartnerQualStatusEnum {

    PENDING("pending", "审核中"),
    APPROVED("approved", "已通过"),
    REJECTED("rejected", "已驳回"),
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    PartnerQualStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerQualStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQualStatusEnum item : values()) {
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
        PartnerQualStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}