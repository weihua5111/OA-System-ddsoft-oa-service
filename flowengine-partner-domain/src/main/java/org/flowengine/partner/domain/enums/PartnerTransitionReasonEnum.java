package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 状态流转原因码（契约 01 卷 §1.5 status_transition_reason，N10）。
 * 20261116-chenweihua：契约先行补充（demo 未定义原因码）——
 * POST /partner/info/status 目标为 frozen/exited/blacklisted 时 reasonCode 必填且须在本枚举内，
 * 落 fe_partner_change_log.reason_code 内部列。label 为后端释义（契约未给中文文案）。
 */
@Getter
public enum PartnerTransitionReasonEnum {

    QUOTA_EXCEEDED("quota_exceeded", "额度超限"),
    CREDIT_EXCEEDED("credit_exceeded", "信用超限"),
    COMPLIANCE_FROZEN("compliance_frozen", "合规冻结"),
    RISK_REVIEW("risk_review", "风险审查"),
    NO_BUSINESS("no_business", "无业务往来"),
    CONTRACT_EXPIRED("contract_expired", "合同到期"),
    MANUAL("manual", "人工调整"),
    BLACKLIST("blacklist", "列入黑名单");

    private final String code;
    private final String label;

    PartnerTransitionReasonEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerTransitionReasonEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerTransitionReasonEnum item : values()) {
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
        PartnerTransitionReasonEnum item = of(code);
        return item == null ? code : item.label;
    }
}
