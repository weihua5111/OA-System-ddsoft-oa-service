package org.flowengine.studio.application.ai.context;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP1：视觉链路预算（单 run 调用次数/token/成本/diff 轮数上限与超限降级）单测。 */
@Tag("local")
class VisualBudgetGuardTest {

    @Test
    void policyDefaultsClampDiffRoundsToAtMostThree() {
        VisualBudgetGuard.Policy defaults = VisualBudgetGuard.Policy.defaults();
        assertEquals(3, defaults.maxDiffRounds(), "默认 diff ≤3 轮");
        assertEquals(8, defaults.maxModelCalls());
        assertEquals(60_000L, defaults.maxTokens());
        assertEquals(1.0d, defaults.maxCostUsd(), 1e-9);
        VisualBudgetGuard.Policy clamped = new VisualBudgetGuard.Policy(5, 1000, 1.0d, 99);
        assertEquals(3, clamped.maxDiffRounds(), "配置超过 3 轮时硬夹到 3");
        VisualBudgetGuard.Policy lower = new VisualBudgetGuard.Policy(5, 1000, 1.0d, 2);
        assertEquals(2, lower.maxDiffRounds(), "允许低于 3 轮的配置");
        VisualBudgetGuard.Policy negatives = new VisualBudgetGuard.Policy(-1, -5, -1.0d, -3);
        assertEquals(0, negatives.maxModelCalls());
        assertEquals(0L, negatives.maxTokens());
        assertEquals(0.0d, negatives.maxCostUsd(), 1e-9);
        assertEquals(0, negatives.maxDiffRounds());

        ContextProperties properties = new ContextProperties();
        properties.setVisualMaxModelCalls(4);
        properties.setVisualMaxTokens(20_000L);
        properties.setVisualMaxCostUsd(0.5d);
        properties.setVisualMaxDiffRounds(10);
        VisualBudgetGuard guard = new VisualBudgetGuard(properties, null);
        assertEquals(4, guard.policy().maxModelCalls());
        assertEquals(20_000L, guard.policy().maxTokens());
        assertEquals(0.5d, guard.policy().maxCostUsd(), 1e-9);
        assertEquals(3, guard.policy().maxDiffRounds());
    }

    @Test
    void modelCallCapDegradesAndBlocksFurtherCalls() {
        VisualBudgetGuard guard = new VisualBudgetGuard(
                new VisualBudgetGuard.Policy(2, 100_000L, 100.0d, 3), null);
        VisualBudgetGuard.Session session = guard.startRun();

        VisualBudgetGuard.Decision first = guard.beginModelCall(session);
        assertTrue(first.allowed());
        assertFalse(first.degraded());
        assertEquals(VisualBudgetGuard.CODE_OK, first.code());
        assertEquals(1, first.snapshot().modelCallsUsed());

        VisualBudgetGuard.Decision second = guard.beginModelCall(session);
        assertTrue(second.allowed());
        assertEquals(2, second.snapshot().modelCallsUsed());

        VisualBudgetGuard.Decision third = guard.beginModelCall(session);
        assertFalse(third.allowed());
        assertTrue(third.degraded());
        assertEquals(VisualBudgetGuard.CODE_MODEL_CALLS, third.code());
        assertFalse(third.reasons().isEmpty());
        assertTrue(third.reasons().get(0).contains("上限 2"), third.reasons().toString());
        assertEquals(2, third.snapshot().modelCallsUsed(), "被拒调用不得继续增加计数");

        VisualBudgetGuard.Decision fourth = guard.beginModelCall(session);
        assertFalse(fourth.allowed());
        assertTrue(fourth.degraded());
        assertEquals(VisualBudgetGuard.CODE_MODEL_CALLS, fourth.code(), "降级粘滞：后续调用沿用首次降级原因");

        VisualBudgetGuard.Decision diff = guard.beginDiffRound(session, 1);
        assertFalse(diff.allowed());
        assertTrue(diff.degraded());
        assertEquals(VisualBudgetGuard.CODE_MODEL_CALLS, diff.code(), "已降级会话拒绝继续 diff");
    }

    @Test
    void tokenCapDegradesAfterModelCallCompletion() {
        VisualBudgetGuard guard = new VisualBudgetGuard(
                new VisualBudgetGuard.Policy(10, 1000L, 100.0d, 3), null);
        VisualBudgetGuard.Session session = guard.startRun();
        assertTrue(guard.beginModelCall(session).allowed());

        VisualBudgetGuard.Decision within = guard.completeModelCall(session, 600, 300, 0.1d);
        assertTrue(within.allowed());
        assertFalse(within.degraded());
        assertEquals(900L, within.snapshot().tokensUsed(), "未超上限应允许");

        assertTrue(guard.beginModelCall(session).allowed());
        VisualBudgetGuard.Decision exceeded = guard.completeModelCall(session, 1, 100, 0.0d);
        assertFalse(exceeded.allowed());
        assertTrue(exceeded.degraded());
        assertEquals(VisualBudgetGuard.CODE_TOKENS, exceeded.code());
        assertTrue(exceeded.reasons().stream().anyMatch(reason -> reason.contains("超过上限 1000")),
                exceeded.reasons().toString());
        assertEquals(1001L, exceeded.snapshot().tokensUsed());

        VisualBudgetGuard.Decision next = guard.beginModelCall(session);
        assertFalse(next.allowed());
        assertEquals(VisualBudgetGuard.CODE_TOKENS, next.code());
    }

    @Test
    void costCapUsesConfiguredModelPricesAndDegradesOverBudget() {
        ContextProperties priced = new ContextProperties();
        priced.setDefaultInputPricePer1k(1.0d);
        priced.setDefaultOutputPricePer1k(2.0d);
        GenerationCostTracker tracker = new GenerationCostTracker(priced);
        VisualBudgetGuard guard = new VisualBudgetGuard(
                new VisualBudgetGuard.Policy(10, 100_000L, 1.0d, 3), tracker);
        VisualBudgetGuard.Session session = guard.startRun();

        assertTrue(guard.beginModelCall(session).allowed());
        VisualBudgetGuard.Decision over = guard.completeModelCall(session, "model-x", 500, 300);
        // 500/1000*1.0 + 300/1000*2.0 = 1.1 USD > 1.0
        assertFalse(over.allowed());
        assertTrue(over.degraded());
        assertEquals(VisualBudgetGuard.CODE_COST, over.code());
        assertEquals(1.1d, over.snapshot().costUsedUsd(), 1e-9);
        assertTrue(over.reasons().stream().anyMatch(reason -> reason.contains("超过上限 1.0 USD")),
                over.reasons().toString());

        ContextProperties zeroPrice = new ContextProperties();
        VisualBudgetGuard zeroGuard = new VisualBudgetGuard(
                new VisualBudgetGuard.Policy(10, 100_000L, 1.0d, 3), new GenerationCostTracker(zeroPrice));
        VisualBudgetGuard.Session zeroSession = zeroGuard.startRun();
        assertTrue(zeroGuard.beginModelCall(zeroSession).allowed());
        VisualBudgetGuard.Decision zeroCost = zeroGuard.completeModelCall(zeroSession, "any", 50_000, 50_000);
        assertTrue(zeroCost.allowed(), "价格表默认 0 时成本恒为 0，不触发成本降级");
        assertFalse(zeroCost.degraded());
        assertEquals(0.0d, zeroCost.snapshot().costUsedUsd(), 1e-9);
    }

    @Test
    void diffRoundCapDefaultsToThreeAndDegradesOnFourth() {
        VisualBudgetGuard guard = new VisualBudgetGuard(VisualBudgetGuard.Policy.defaults(), null);
        VisualBudgetGuard.Session session = guard.startRun();
        for (int round = 1; round <= 3; round++) {
            VisualBudgetGuard.Decision decision = guard.beginDiffRound(session, round);
            assertTrue(decision.allowed(), "第 " + round + " 轮 diff 应允许");
            assertFalse(decision.degraded());
            assertEquals(round, decision.snapshot().diffRoundsUsed());
        }
        VisualBudgetGuard.Decision fourth = guard.beginDiffRound(session, 4);
        assertFalse(fourth.allowed());
        assertTrue(fourth.degraded());
        assertEquals(VisualBudgetGuard.CODE_DIFF_ROUNDS, fourth.code());
        assertTrue(fourth.reasons().stream().anyMatch(reason -> reason.contains("超过上限 3")),
                fourth.reasons().toString());
        assertEquals(3, fourth.snapshot().diffRoundsUsed());

        VisualBudgetGuard.Decision retry = guard.beginDiffRound(session, 2);
        assertFalse(retry.allowed());
        assertTrue(retry.degraded());
        assertEquals(VisualBudgetGuard.CODE_DIFF_ROUNDS, retry.code());

        VisualBudgetGuard guardZero = new VisualBudgetGuard(
                new VisualBudgetGuard.Policy(5, 1000, 1.0d, 0), null);
        VisualBudgetGuard.Session zeroSession = guardZero.startRun();
        VisualBudgetGuard.Decision noRounds = guardZero.beginDiffRound(zeroSession, 1);
        assertFalse(noRounds.allowed());
        assertTrue(noRounds.degraded());
        assertEquals(VisualBudgetGuard.CODE_DIFF_ROUNDS, noRounds.code());
    }

    @Test
    void rejectsInvalidSessionAndRound() {
        VisualBudgetGuard guard = new VisualBudgetGuard(VisualBudgetGuard.Policy.defaults(), null);
        assertThrows(IllegalArgumentException.class, () -> guard.beginModelCall(null));
        assertThrows(IllegalArgumentException.class, () -> guard.completeModelCall(null, 1, 1, 0.0d));
        assertThrows(IllegalArgumentException.class, () -> guard.beginDiffRound(null, 1));
        VisualBudgetGuard.Session session = guard.startRun();
        assertThrows(IllegalArgumentException.class, () -> guard.beginDiffRound(session, 0));
        assertThrows(IllegalArgumentException.class, () -> guard.beginDiffRound(session, -1));
    }
}
