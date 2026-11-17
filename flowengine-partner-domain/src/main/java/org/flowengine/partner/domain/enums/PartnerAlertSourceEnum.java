package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 监控告警来源（契约 05 卷 §5.7 专项族 audit，字典 alert_source）。
 * 20261116-chenweihua：真源 demo/audit.ts AlertSource / alertSourceLabel。
 * kyb KYB 核验 / financial 财务 / quality 质量 / delivery 交付 / compliance 合规。
 */
@Getter
public enum PartnerAlertSourceEnum {

    KYB("kyb", "KYB 核验"),
    FINANCIAL("financial", "财务"),
    QUALITY("quality", "质量"),
    DELIVERY("delivery", "交付"),
    COMPLIANCE("compliance", "合规");

    private final String code;
    private final String label;

    PartnerAlertSourceEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerAlertSourceEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAlertSourceEnum item : values()) {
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
        PartnerAlertSourceEnum item = of(code);
        return item == null ? code : item.label;
    }
}