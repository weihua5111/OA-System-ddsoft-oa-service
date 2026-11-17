package org.flowengine.partner.application.support;

import lombok.Getter;
import org.flowengine.partner.domain.enums.PartnerTierQuadrantEnum;

import java.math.BigDecimal;
import java.util.List;

/**
 * Kraljic 分层政策种子与象限判定（契约 01 卷 §1.3 partnerTier/update，demo governance.ts 逐字）。
 * 20261116-chenweihua：tierPolicySeed / policyOf / quadrantOf 三个真源收敛到这一处，
 * 分层调整（quadrant 触发 7 政策字段重算）与新建缺省象限共用，避免两处各算一套。
 *
 * <p>policyOf 非法象限回退 T3（demo {@code tierPolicySeed.find(...) ?? tierPolicySeed[2]} 逐字）。
 */
public final class PartnerTierPolicy {

    /** 高采购额阈值（万元，demo quadrantOf 逐字：spend >= 800） */
    private static final double HIGH_SPEND = 800d;

    /** 高风险阈值（demo quadrantOf 逐字：risk >= 40） */
    private static final int HIGH_RISK = 40;

    /** 政策种子（demo tierPolicySeed 逐字，顺序 T1~T4；rebateTier/desc 属 04 卷展示字段，本卷不落库） */
    private static final List<Policy> SEED = List.of(
            new Policy("T1", "战略伙伴", "strategic", "L4", 3, "总监 + 总经理", 60, true),
            new Policy("T2", "优选伙伴", "leverage", "L3", 6, "总监", 45, true),
            new Policy("T3", "常规伙伴", "routine", "L2", 12, "经理", 30, false),
            new Policy("T4", "保障观察", "bottleneck", "L2", 6, "总监", 30, false)
    );

    private PartnerTierPolicy() {
    }

    /** 按象限取政策；非法/空象限回退 T3（demo policyOf 逐字） */
    public static Policy policyOf(String quadrant) {
        for (Policy policy : SEED) {
            if (policy.getQuadrant().equals(quadrant)) {
                return policy;
            }
        }
        return SEED.get(2);
    }

    /**
     * 依据采购额与风险分判定 Kraljic 象限（demo quadrantOf 逐字）：
     * 高采购+高风险=strategic / 高采购+低风险=leverage / 低采购+高风险=bottleneck / else=routine。
     *
     * @param spend 年度采购额（万元），null 按 0
     * @param risk  供应风险评分 0~100，null 按 0
     */
    public static String quadrantOf(BigDecimal spend, Integer risk) {
        boolean highSpend = (spend == null ? 0d : spend.doubleValue()) >= HIGH_SPEND;
        boolean highRisk = (risk == null ? 0 : risk) >= HIGH_RISK;
        if (highSpend && highRisk) {
            return PartnerTierQuadrantEnum.STRATEGIC.getCode();
        }
        if (highSpend) {
            return PartnerTierQuadrantEnum.LEVERAGE.getCode();
        }
        if (highRisk) {
            return PartnerTierQuadrantEnum.BOTTLENECK.getCode();
        }
        return PartnerTierQuadrantEnum.ROUTINE.getCode();
    }

    /** 分层政策（7 个随象限重算的字段 + 象限本身） */
    @Getter
    public static final class Policy {

        private final String tierCode;
        private final String tierName;
        private final String quadrant;
        private final String governanceLevel;
        private final Integer reviewCycle;
        private final String approvalLevel;
        private final Integer paymentTerm;
        private final Boolean qbrEnabled;

        private Policy(String tierCode, String tierName, String quadrant, String governanceLevel,
                       Integer reviewCycle, String approvalLevel, Integer paymentTerm, Boolean qbrEnabled) {
            this.tierCode = tierCode;
            this.tierName = tierName;
            this.quadrant = quadrant;
            this.governanceLevel = governanceLevel;
            this.reviewCycle = reviewCycle;
            this.approvalLevel = approvalLevel;
            this.paymentTerm = paymentTerm;
            this.qbrEnabled = qbrEnabled;
        }
    }
}