package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 审核计划状态（契约 05 卷 §5.7 专项族 audit，字典 audit_status）。
 * 20261116-chenweihua：真源 demo/audit.ts AuditStatus / auditStatusLabel。
 * planned 待审核 → in_progress 审核中 → completed 已完成；planned/in_progress 可 cancelled 已取消。
 */
@Getter
public enum PartnerAuditStatusEnum {

    PLANNED("planned", "待审核"),
    IN_PROGRESS("in_progress", "审核中"),
    COMPLETED("completed", "已完成"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerAuditStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerAuditStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerAuditStatusEnum item : values()) {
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
        PartnerAuditStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}