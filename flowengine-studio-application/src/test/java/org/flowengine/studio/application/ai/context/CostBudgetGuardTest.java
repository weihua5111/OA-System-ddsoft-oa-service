package org.flowengine.studio.application.ai.context;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP2：成本预算告警/降级（OK → WARN → DEGRADED，不静默）单测。 */
@Tag("local")
class CostBudgetGuardTest {

    private static ContextProperties properties() {
        ContextProperties properties = new ContextProperties();
        properties.setDailyTokenBudget(1000L);
        properties.setDailyCostBudgetUsd(10.0d);
        properties.setRunTokenBudget(1000L);
        properties.setRunCostBudgetUsd(1.0d);
        properties.setBudgetWarnRatio(0.8d);
        return properties;
    }

    private static GenerationCostTracker.CostReport report(long totalTokens, double cost) {
        return new GenerationCostTracker.CostReport(1, totalTokens, 0L, totalTokens, cost, Map.of(), Map.of(), null, null);
    }

    @Test
    void dailyEvaluationReturnsOkWarnAndDegraded() {
        CostBudgetGuard guard = new CostBudgetGuard(properties());
        CostBudgetGuard.BudgetDecision ok = guard.evaluateDaily(report(500, 1.0d));
        assertEquals(CostBudgetGuard.LEVEL_OK, ok.level());
        assertFalse(ok.alert());
        assertFalse(ok.degrade());
        assertTrue(ok.reasons().isEmpty());

        CostBudgetGuard.BudgetDecision warn = guard.evaluateDaily(report(800, 0.0d));
        assertEquals(CostBudgetGuard.LEVEL_WARN, warn.level());
        assertTrue(warn.alert());
        assertFalse(warn.degrade());
        assertTrue(warn.reasons().stream().anyMatch(reason -> reason.startsWith("DAILY_TOKEN_BUDGET_WARN")),
                warn.reasons().toString());

        CostBudgetGuard.BudgetDecision costWarn = guard.evaluateDaily(report(0, 8.0d));
        assertEquals(CostBudgetGuard.LEVEL_WARN, costWarn.level());
        assertTrue(costWarn.reasons().stream().anyMatch(reason -> reason.startsWith("DAILY_COST_BUDGET_WARN")));

        CostBudgetGuard.BudgetDecision tokenExceeded = guard.evaluateDaily(report(1001, 0.0d));
        assertEquals(CostBudgetGuard.LEVEL_DEGRADED, tokenExceeded.level());
        assertTrue(tokenExceeded.alert());
        assertTrue(tokenExceeded.degrade());
        assertTrue(tokenExceeded.reasons().stream().anyMatch(reason -> reason.startsWith("DAILY_TOKEN_BUDGET_EXCEEDED")),
                tokenExceeded.reasons().toString());

        CostBudgetGuard.BudgetDecision costExceeded = guard.evaluateDaily(report(0, 10.01d));
        assertEquals(CostBudgetGuard.LEVEL_DEGRADED, costExceeded.level());
        assertTrue(costExceeded.degrade());
        assertTrue(costExceeded.reasons().stream().anyMatch(reason -> reason.startsWith("DAILY_COST_BUDGET_EXCEEDED")));

        assertEquals(CostBudgetGuard.LEVEL_OK, guard.evaluateDaily(null).level(), "空报告视为 OK");
    }

    @Test
    void runEvaluationUsesRunThresholdsAndMergesCombinedDecision() {
        CostBudgetGuard guard = new CostBudgetGuard(properties());
        assertEquals(CostBudgetGuard.LEVEL_OK, guard.evaluateRun(100, 100, 0.5d).level());
        CostBudgetGuard.BudgetDecision warn = guard.evaluateRun(100, 100, 0.85d);
        assertEquals(CostBudgetGuard.LEVEL_WARN, warn.level());
        assertTrue(warn.reasons().stream().anyMatch(reason -> reason.startsWith("RUN_COST_BUDGET_WARN")));

        CostBudgetGuard.BudgetDecision tokenExceeded = guard.evaluateRun(600, 401, 0.0d);
        assertEquals(CostBudgetGuard.LEVEL_DEGRADED, tokenExceeded.level());
        assertTrue(tokenExceeded.degrade());
        assertTrue(tokenExceeded.reasons().stream().anyMatch(reason -> reason.startsWith("RUN_TOKEN_BUDGET_EXCEEDED")));
        assertEquals(1001L, tokenExceeded.totalTokens());

        CostBudgetGuard.BudgetDecision costExceeded = guard.evaluateRun(0, 0, 1.01d);
        assertEquals(CostBudgetGuard.LEVEL_DEGRADED, costExceeded.level());
        assertTrue(costExceeded.reasons().stream().anyMatch(reason -> reason.startsWith("RUN_COST_BUDGET_EXCEEDED")));

        CostBudgetGuard.BudgetDecision combined = guard.evaluateCombined(report(800, 0.0d), 600, 401, 0.0d);
        assertEquals(CostBudgetGuard.LEVEL_DEGRADED, combined.level());
        assertTrue(combined.alert());
        assertTrue(combined.degrade());
        assertTrue(combined.reasons().size() >= 2, combined.reasons().toString());

        CostBudgetGuard.BudgetDecision combinedOk = guard.evaluateCombined(report(100, 0.1d), 100, 100, 0.1d);
        assertEquals(CostBudgetGuard.LEVEL_OK, combinedOk.level());
        assertFalse(combinedOk.alert());
        assertEquals(0, combinedOk.reasons().size());
    }

    @Test
    void nonPositiveThresholdsDisableTheirChecksAndRatioFallsBackToDefault() {
        ContextProperties properties = properties();
        properties.setDailyTokenBudget(0L);
        properties.setDailyCostBudgetUsd(-1.0d);
        properties.setRunTokenBudget(0L);
        properties.setRunCostBudgetUsd(0.0d);
        properties.setBudgetWarnRatio(5.0d);
        CostBudgetGuard guard = new CostBudgetGuard(properties);
        CostBudgetGuard.BudgetDecision daily = guard.evaluateDaily(report(99_999_999L, 9999.0d));
        assertEquals(CostBudgetGuard.LEVEL_OK, daily.level(), "阈值 <=0 表示关闭该项");
        CostBudgetGuard.BudgetDecision run = guard.evaluateRun(1_000_000, 1_000_000, 999.0d);
        assertEquals(CostBudgetGuard.LEVEL_OK, run.level());

        // 预算极不合理的 warnRatio 回退默认 0.8：800/1000 触发 WARN
        ContextProperties ratioProps = properties();
        ratioProps.setBudgetWarnRatio(5.0d);
        assertEquals(CostBudgetGuard.LEVEL_WARN, new CostBudgetGuard(ratioProps).evaluateDaily(report(800, 0.0d)).level());
    }
}
