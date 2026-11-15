package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 付款计划呈现状态（契约 02 卷 §2.4，真源 demo/settlement.ts PlanStatus）。
 * 发票侧视角，不等于付款申请状态：只有已挂账/已付款的发票才具备付款计划。
 */
@Getter
public enum PartnerPlanStatusEnum {

    UNPAID("unpaid", "待付款"),
    APPROVING("approving", "审批中"),
    APPROVED("approved", "已批准"),
    PAID("paid", "已付款"),
    SUSPENDED("suspended", "付款挂起"),
    NONE("none", "无付款计划");

    private final String code;
    private final String label;

    PartnerPlanStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerPlanStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerPlanStatusEnum item : values()) {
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
        PartnerPlanStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}