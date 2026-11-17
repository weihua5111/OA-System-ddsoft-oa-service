package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 承接方案状态（契约 05 卷 §5.8 专项族 exit，字典 successor_status）。
 * 20261116-chenweihua：真源 demo/exit.ts SuccessorStatus / successorStatusLabel。
 * proposed 待确认 → confirmed 已确认 → active 承接生效。
 */
@Getter
public enum PartnerSuccessorStatusEnum {

    PROPOSED("proposed", "待确认"),
    CONFIRMED("confirmed", "已确认"),
    ACTIVE("active", "承接生效");

    private final String code;
    private final String label;

    PartnerSuccessorStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerSuccessorStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSuccessorStatusEnum item : values()) {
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
        PartnerSuccessorStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}