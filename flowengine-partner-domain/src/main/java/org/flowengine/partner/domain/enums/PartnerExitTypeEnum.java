package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 退出类型（契约 05 卷 §5.8 专项族 exit，字典 exit_type）。
 * 20261116-chenweihua：真源 demo/exit.ts ExitType / exitTypeLabel。
 */
@Getter
public enum PartnerExitTypeEnum {

    VOLUNTARY("voluntary", "主动退出"),
    INVOLUNTARY("involuntary", "被动退出");

    private final String code;
    private final String label;

    PartnerExitTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerExitTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerExitTypeEnum item : values()) {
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
        PartnerExitTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}