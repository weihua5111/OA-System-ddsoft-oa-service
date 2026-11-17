package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 审核类型（契约 05 卷 §5.7 专项族 audit，字典 audit_type）。
 * 20261116-chenweihua：真源 demo/audit.ts AuditType / auditTypeLabel。
 * onsite 现场审核 / document 文档审核 / special 专项审核。
 */
@Getter
public enum PartnerAuditTypeEnum {

    ONSITE("onsite", "现场审核"),
    DOCUMENT("document", "文档审核"),
    SPECIAL("special", "专项审核");

    private final String code;
    private final String label;

    PartnerAuditTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerAuditTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAuditTypeEnum item : values()) {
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
        PartnerAuditTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}