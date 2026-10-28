package org.flowengine.crm.domain.enums;

/**
 * 审批单业务类型。
 * 20261026-chenweihua：九类业务共用一张审批表，靠这个枚举区分来源。
 * 枚举收敛在这里，是为了让「新增一种可审批业务」只需要加一个枚举值 + 一条权限，
 * 而不是去改审批流程的 if 链。
 */
public enum ApprovalBizTypeEnum {

    /** 订单 */
    ORDER("order", "订单"),
    /** 回款 */
    PAYMENT("payment", "回款"),
    /** 退款 */
    REFUND("refund", "退款"),
    /** 报销 */
    REIMBURSEMENT("reimbursement", "报销"),
    /** 请假 */
    LEAVE("leave", "请假"),
    /** 出差 */
    TRAVEL("travel", "出差"),
    /** 借款 */
    LOAN("loan", "借款"),
    /** 请示 */
    REQUEST("request", "请示"),
    /** 拜访 */
    VISIT("visit", "拜访");

    private final String code;
    private final String label;

    ApprovalBizTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static ApprovalBizTypeEnum ofCode(String code) {
        for (ApprovalBizTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
