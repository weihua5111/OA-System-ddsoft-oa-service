package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.EvalConclusion;

/**
 * 评价结论规则（R-EVL-001）：存在重大缺陷 → 评价结论「无效」；无重大缺陷且有缺陷 → 「有效」；无缺陷 → 暂无结论。
 */
public final class EvaluationConclusionRule {

    private EvaluationConclusionRule() {
    }

    public static EvalConclusion conclude(Integer majorDeficiencyCount, Integer totalDeficiencyCount) {
        int major = majorDeficiencyCount == null ? 0 : majorDeficiencyCount;
        int total = totalDeficiencyCount == null ? 0 : totalDeficiencyCount;
        if (total <= 0) {
            return EvalConclusion.NA;
        }
        return major > 0 ? EvalConclusion.INVALID : EvalConclusion.VALID;
    }
}
