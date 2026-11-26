package org.flowengine.answer.domain.enums;

/**
 * 悬赏状态机。
 * 20261126-chenweihua：问答系统重构设计说明书 §4.2——none→active→settled/refunded，单向；
 * active 才可结算/退还；结算/退还后不可再设悬赏（一题一悬赏）。
 * 状态码与库表 qa_question.bounty_status varchar(10) 逐字对应，禁止在服务层散落字符串字面量。
 */
public enum BountyStatus {

    /** 未设悬赏：初始态，唯一允许 startBounty 的入口 */
    NONE("none"),
    /** 悬赏进行中：积分已冻结，可结算或到期退还 */
    ACTIVE("active"),
    /** 已结算：采纳时悬赏额转给回答者，终态 */
    SETTLED("settled"),
    /** 已退还：到期未采纳，积分退回提问者，终态 */
    REFUNDED("refunded");

    private final String code;

    BountyStatus(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
