package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 监控告警状态（契约 05 卷 §5.7 专项族 audit，字典 alert_status）。
 * 20261116-chenweihua：真源 demo/audit.ts AlertStatus / alertStatusLabel。
 * open 待处理 → acknowledged 已认领 → resolved 已解除（open/acknowledged 均可直接解除）。
 */
@Getter
public enum PartnerAlertStatusEnum {

    OPEN("open", "待处理"),
    ACKNOWLEDGED("acknowledged", "已认领"),
    RESOLVED("resolved", "已解除");

    private final String code;
    private final String label;

    PartnerAlertStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerAlertStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAlertStatusEnum item : values()) {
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
        PartnerAlertStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}