package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 投诉建议状态（契约 06 卷 §6.8，字典 tender_feedback_status）。
 * 20261117-chenweihua：真源 demo/procurement-home.ts FEEDBACK_STATUS_LABEL。
 * accepted→processing→replied（后台回复/推进预留）。
 */
@Getter
public enum TenderFeedbackStatusEnum {

    ACCEPTED("accepted", "已受理"),
    PROCESSING("processing", "处理中"),
    REPLIED("replied", "已回复");

    private final String code;
    private final String label;

    TenderFeedbackStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderFeedbackStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderFeedbackStatusEnum item : values()) {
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
        TenderFeedbackStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}