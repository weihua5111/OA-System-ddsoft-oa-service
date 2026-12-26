package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.EvalConclusion;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("local")
class EvaluationConclusionRuleTest {

    @Test
    void majorDeficiencyMakesConclusionInvalid() {
        assertEquals(EvalConclusion.INVALID, EvaluationConclusionRule.conclude(1, 12));
        assertEquals(EvalConclusion.INVALID, EvaluationConclusionRule.conclude(2, 5));
    }

    @Test
    void noMajorDeficiencyIsValid() {
        assertEquals(EvalConclusion.VALID, EvaluationConclusionRule.conclude(0, 7));
        assertEquals(EvalConclusion.VALID, EvaluationConclusionRule.conclude(0, 1));
    }

    @Test
    void noDeficiencyIsNa() {
        assertEquals(EvalConclusion.NA, EvaluationConclusionRule.conclude(0, 0));
        assertEquals(EvalConclusion.NA, EvaluationConclusionRule.conclude(null, null));
    }
}
