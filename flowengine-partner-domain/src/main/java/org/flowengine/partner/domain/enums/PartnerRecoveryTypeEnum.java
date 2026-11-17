package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 资产回收项类型（契约 05 卷 §5.8 专项族 exit，字典 recovery_type）。
 * 20261116-chenweihua：真源 demo/exit.ts RecoveryType / recoveryTypeLabel。
 */
@Getter
public enum PartnerRecoveryTypeEnum {

    INVENTORY("inventory", "库存"),
    ASSET("asset", "资产"),
    TOOLING("tooling", "工装模具"),
    DOCUMENT("document", "资料文档");

    private final String code;
    private final String label;

    PartnerRecoveryTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerRecoveryTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRecoveryTypeEnum item : values()) {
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
        PartnerRecoveryTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}