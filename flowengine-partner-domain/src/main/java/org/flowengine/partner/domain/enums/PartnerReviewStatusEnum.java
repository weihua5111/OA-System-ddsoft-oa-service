package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 复审计划状态（契约 01 卷 §1.5 review_plan_status）。
 * 20261116-chenweihua：v1.1 修正 —— 以前端 ReviewStatus 为准 pending/in_progress/done/overdue，
 * 旧稿 doing 为笔误。label 逐字取 demo governance.ts reviewStatusLabel。
 */
@Getter
public enum PartnerReviewStatusEnum {

    PENDING("pending", "待复审"),
    IN_PROGRESS("in_progress", "复审中"),
    DONE("done", "已完成"),
    OVERDUE("overdue", "已逾期");

    private final String code;
    private final String label;

    PartnerReviewStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerReviewStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerReviewStatusEnum item : values()) {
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
        PartnerReviewStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
