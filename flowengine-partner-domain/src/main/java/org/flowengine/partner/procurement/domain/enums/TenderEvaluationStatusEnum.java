package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 评标状态（契约 06 卷 §6.2，字典 tender_evaluation_status）。
 * 20261117-chenweihua：真源 demo/procurement.ts evaluationStatusLabel。
 * committee_formed→reviewing→scored→reported。
 */
@Getter
public enum TenderEvaluationStatusEnum {

    COMMITTEE_FORMED("committee_formed", "委员会已组建"),
    REVIEWING("reviewing", "评审中"),
    SCORED("scored", "已打分"),
    REPORTED("reported", "已出报告");

    private final String code;
    private final String label;

    TenderEvaluationStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderEvaluationStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderEvaluationStatusEnum item : values()) {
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
        TenderEvaluationStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 未完成评标（committee_formed/reviewing，内部待办计数口径） */
    public static boolean isUnfinished(String code) {
        return COMMITTEE_FORMED.code.equals(code) || REVIEWING.code.equals(code);
    }
}