package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 发现项状态（契约 05 卷 §5.7 专项族 audit，字典 finding_status）。
 * 20261116-chenweihua：真源 demo/audit.ts FindingStatus / findingStatusLabel。
 * open 待整改 → rectifying 整改中 → verified 已验证 → closed 已关闭；验证未通过退回 open。
 */
@Getter
public enum PartnerFindingStatusEnum {

    OPEN("open", "待整改"),
    RECTIFYING("rectifying", "整改中"),
    VERIFIED("verified", "已验证"),
    CLOSED("closed", "已关闭");

    private final String code;
    private final String label;

    PartnerFindingStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerFindingStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerFindingStatusEnum item : values()) {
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
        PartnerFindingStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}