package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 统一审批业务来源（契约 05 卷 §5.9 专项族 workflow，字典 approval_source）。
 * 20261116-chenweihua：真源 demo/workflow.ts ApprovalSource / approvalSourceLabel。
 * 各来源对应 SLA 时限规则见 PartnerWorkflowSla.SLA_RULES。
 */
@Getter
public enum PartnerApprovalSourceEnum {

    ADMISSION("admission", "准入评审"),
    SOURCING("sourcing", "询比价"),
    PURCHASE_ORDER("purchase_order", "PO 确认"),
    PRICE_PROTECTION("price_protection", "价格保护"),
    INCENTIVE("incentive", "激励计提"),
    TIER("tier", "分层调整"),
    EXIT("exit", "退出审批"),
    CONTRACT("contract", "合同审批");

    private final String code;
    private final String label;

    PartnerApprovalSourceEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerApprovalSourceEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerApprovalSourceEnum item : values()) {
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
        PartnerApprovalSourceEnum item = of(code);
        return item == null ? code : item.label;
    }
}