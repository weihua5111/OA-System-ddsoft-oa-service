package org.flowengine.reservation.domain.enums;

/**
 * 派单策略枚举
 * 20261007-chenweihua：依据功能方案 §4.5 定义，是自动派单规则链的五种命中策略。
 *
 * <p>五条策略是<b>兜底优先级</b>而非并列：能力匹配筛人→ 最闲/轮询选人 → 指定人兜底 →
 * 仍无解则进抢单池或转人工。执行顺序由 fe_rsv_dispatch_rule.rule_chain 的权重配置，
 * 本枚举只提供策略名与可读说明，供派单记录留痕与工作台展示「为什么派给他」。
 */
public enum DispatchStrategyEnum {

    /** 能力匹配：按 match_tags 命中最多的受约人，同分比负载 */
    SKILL_MATCH("skill_match", "能力匹配"),
    /** 最闲：当前在途单最少者，同分比评分 */
    LEAST_LOAD("least_load", "负载最低"),
    /** 轮询：用 rule.cursor_value 游标轮转，避免长期压在同一人 */
    ROUND_ROBIN("round_robin", "轮流派单"),
    /** 指定人：fixed 策略，直接派给 fixed_resource_id */
    FIXED("fixed", "指定资源"),
    /** 抢单池：前四种都无解时进池，由受约人抢 */
    POOL_CLAIM("pool_claim", "抢单池");

    private final String code;
    private final String label;

    DispatchStrategyEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    /** 策略说明，派单记录 hit_trace 与工作台候选项「命中原因」直接展示 */
    public String getLabel() {
        return label;
    }
}