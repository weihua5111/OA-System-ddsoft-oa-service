package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 发现项严重度（契约 05 卷 §5.7 专项族 audit，字典 finding_severity）。
 * 20261116-chenweihua：真源 demo/audit.ts FindingSeverity / severityLabel / RECTIFY_DAYS。
 * 整改时限按严重度分级：重大 30 / 一般 60 / 观察 90（后端按同一张表算 due_date = opened_at + 时限）。
 */
@Getter
public enum PartnerFindingSeverityEnum {

    MAJOR("major", "重大", 30),
    MINOR("minor", "一般", 60),
    OBSERVATION("observation", "观察", 90);

    private final String code;
    private final String label;
    /** 整改时限（天），demo RECTIFY_DAYS */
    private final int rectifyDays;

    PartnerFindingSeverityEnum(String code, String label, int rectifyDays) {
        this.code = code;
        this.label = label;
        this.rectifyDays = rectifyDays;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerFindingSeverityEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerFindingSeverityEnum item : values()) {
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
        PartnerFindingSeverityEnum item = of(code);
        return item == null ? code : item.label;
    }
}