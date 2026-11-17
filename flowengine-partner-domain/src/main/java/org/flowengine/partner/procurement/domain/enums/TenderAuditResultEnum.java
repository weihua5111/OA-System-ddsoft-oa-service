package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 审计结果（契约 06 卷 §6.10，字典 tender_audit_result）。
 * 20261117-chenweihua：真源 demo/procurement.ts auditResultLabel。成功与拦截都写审计。
 */
@Getter
public enum TenderAuditResultEnum {

    SUCCESS("success", "成功"),
    BLOCKED("blocked", "已拦截");

    private final String code;
    private final String label;

    TenderAuditResultEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderAuditResultEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderAuditResultEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        TenderAuditResultEnum item = of(code);
        return item == null ? code : item.label;
    }
}