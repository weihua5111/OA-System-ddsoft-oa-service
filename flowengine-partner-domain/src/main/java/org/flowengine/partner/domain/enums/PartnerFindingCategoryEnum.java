package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 发现项分类（契约 05 卷 §5.7 专项族 audit，字典 finding_category）。
 * 20261116-chenweihua：真源 demo/audit.ts FindingCategory / findingCategoryLabel。
 * quality 质量 / process 工艺 / compliance 合规 / safety 安全 / environment 环境。
 */
@Getter
public enum PartnerFindingCategoryEnum {

    QUALITY("quality", "质量"),
    PROCESS("process", "工艺"),
    COMPLIANCE("compliance", "合规"),
    SAFETY("safety", "安全"),
    ENVIRONMENT("environment", "环境");

    private final String code;
    private final String label;

    PartnerFindingCategoryEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerFindingCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerFindingCategoryEnum item : values()) {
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
        PartnerFindingCategoryEnum item = of(code);
        return item == null ? code : item.label;
    }
}