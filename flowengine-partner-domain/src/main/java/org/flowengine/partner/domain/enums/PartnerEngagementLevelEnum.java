package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 参与度健康度等级（契约 01 卷 §1.4 / 附录 A.17 engagementMetric.level）。
 * 20261116-chenweihua：v1.1 勘误 —— 旧稿 high/medium/low 为笔误，
 * level（数据层参与度等级）与 quadrant（四象限健康等级）均取 excellent/good/watch/risk。
 * label 逐字取 demo governance.ts engagementLevelLabel。
 *
 * <p>两个纯映射函数与 demo 逐字一致，供 engagementMetric create 缺省计算与 health 合成共用：
 * {@link #levelOf(double)} = engagementLevelOf（阈值 80/62/45）；
 * {@link #quadrantOf(String, int)} = healthQuadrantOf（活跃轴 × 治理健康轴，HEALTH_SPLIT=70）。
 */
@Getter
public enum PartnerEngagementLevelEnum {

    EXCELLENT("excellent", "优秀"),
    GOOD("good", "良好"),
    WATCH("watch", "关注"),
    RISK("risk", "风险");

    /** 治理健康分线：低于此值视为绩效 / 合规 / 风险存在缺口（demo HEALTH_SPLIT 逐字） */
    public static final int HEALTH_SPLIT = 70;

    private final String code;
    private final String label;

    PartnerEngagementLevelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerEngagementLevelEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerEngagementLevelEnum item : values()) {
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
        PartnerEngagementLevelEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 参与度总分 → 健康度等级（demo engagementLevelOf 逐字：≥80 excellent / ≥62 good / ≥45 watch / else risk） */
    public static String levelOf(double score) {
        if (score >= 80) {
            return EXCELLENT.code;
        }
        if (score >= 62) {
            return GOOD.code;
        }
        if (score >= 45) {
            return WATCH.code;
        }
        return RISK.code;
    }

    /**
     * 四象限归属（demo healthQuadrantOf 逐字）：活跃轴（数据层参与度等级）× 治理健康轴。
     * active=(excellent|good) × healthy=(healthScore≥70) →
     * active&amp;&amp;healthy=excellent / active=watch / healthy=good / else=risk。
     */
    public static String quadrantOf(String level, int healthScore) {
        boolean active = EXCELLENT.code.equals(level) || GOOD.code.equals(level);
        boolean healthy = healthScore >= HEALTH_SPLIT;
        if (active && healthy) {
            return EXCELLENT.code;
        }
        if (active) {
            return WATCH.code;
        }
        return healthy ? GOOD.code : RISK.code;
    }
}
