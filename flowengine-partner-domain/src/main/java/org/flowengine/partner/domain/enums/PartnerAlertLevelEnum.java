package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 监控告警级别（契约 05 卷 §5.7 专项族 audit，字典 alert_level）。
 * 20261116-chenweihua：真源 demo/audit.ts AlertLevel / alertLevelLabel。
 * high 高 / medium 中 / low 低。
 */
@Getter
public enum PartnerAlertLevelEnum {

    HIGH("high", "高"),
    MEDIUM("medium", "中"),
    LOW("low", "低");

    private final String code;
    private final String label;

    PartnerAlertLevelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerAlertLevelEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAlertLevelEnum item : values()) {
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
        PartnerAlertLevelEnum item = of(code);
        return item == null ? code : item.label;
    }
}