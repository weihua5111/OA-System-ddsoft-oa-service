package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 投诉建议类型（契约 06 卷 §6.8，字典 tender_feedback_kind）。
 * 20261117-chenweihua：真源 demo/procurement-home.ts FEEDBACK_KIND_LABEL。
 */
@Getter
public enum TenderFeedbackKindEnum {

    COMPLAINT("complaint", "投诉"),
    SUGGESTION("suggestion", "建议"),
    REPORT("report", "举报"),
    CONSULT("consult", "咨询");

    private final String code;
    private final String label;

    TenderFeedbackKindEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderFeedbackKindEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderFeedbackKindEnum item : values()) {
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
        TenderFeedbackKindEnum item = of(code);
        return item == null ? code : item.label;
    }
}