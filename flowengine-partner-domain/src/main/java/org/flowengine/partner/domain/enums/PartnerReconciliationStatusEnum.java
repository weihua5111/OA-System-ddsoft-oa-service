package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 对账单状态（契约 02 卷 §2.1 通用资源 reconciliation，真源 demo/srm-schema.ts recStatus）。
 * 草稿 → 待确认 → 已确认 / 有差异（recWf：sent→confirmed/disputed）。
 */
@Getter
public enum PartnerReconciliationStatusEnum {

    DRAFT("draft", "草稿"),
    SENT("sent", "待确认"),
    CONFIRMED("confirmed", "已确认"),
    DISPUTED("disputed", "有差异");

    private final String code;
    private final String label;

    PartnerReconciliationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerReconciliationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerReconciliationStatusEnum item : values()) {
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
        PartnerReconciliationStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}