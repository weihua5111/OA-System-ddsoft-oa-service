package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPrecheckRules.Check;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPrecheckRules.HistoryMatch;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPrecheckRules.PrecheckInput;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPrecheckRules.PrecheckResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * {@link WorkflowPrecheckRules} 纯规则单测：阈值各档、预算、三单、拆分/重复、
 * UNAVAILABLE 诚实性、分数与 verdict 聚合、riskLevel 边界、证据链完整性。
 * 不依赖 Spring / 数据库。
 */
@Tag("local")
@Tag("dev")
class WorkflowPrecheckRulesTest {

    private Check check(PrecheckResult r, String code) {
        Check c = r.find(code);
        assertNotNull(c, "缺少检查项: " + code);
        return c;
    }

    private PrecheckInput basePassingInput() {
        return new PrecheckInput()
                .amount(1000d)
                .budgetLimit(10000d)
                .threeway(1000d, 1000d, 1000d)
                .splitHistory(true, 0d, 0)
                .duplicateHistory(true, List.of())
                .blacklist(false)
                .relatedParty(false);
    }

    // ---------- amount.valid ----------

    @Test
    void amountValidMissingIsUnavailableAndNonPositiveIsFail() {
        PrecheckResult missing = WorkflowPrecheckRules.evaluate(new PrecheckInput());
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(missing, "amount.valid").result);

        PrecheckResult zero = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(0d));
        assertEquals(WorkflowPrecheckRules.FAIL, check(zero, "amount.valid").result);

        PrecheckResult negative = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(-100d));
        assertEquals(WorkflowPrecheckRules.FAIL, check(negative, "amount.valid").result);

        PrecheckResult ok = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(1d));
        assertEquals(WorkflowPrecheckRules.PASS, check(ok, "amount.valid").result);
    }

    // ---------- amount.threshold 各档边界 ----------

    @Test
    void amountThresholdBandsAndBoundaries() {
        assertEquals(WorkflowPrecheckRules.PASS,
                check(WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(5000d)),
                        "amount.threshold").result);

        Check dept = check(WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(5000.01d)),
                "amount.threshold");
        assertEquals(WorkflowPrecheckRules.WARN, dept.result);
        assertFalse(dept.detail.contains("加签"));

        Check upperDept = check(WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(50000d)),
                "amount.threshold");
        assertEquals(WorkflowPrecheckRules.WARN, upperDept.result);
        assertFalse(upperDept.detail.contains("加签"), "50,000 元归属部门负责人档");

        Check countersign = check(WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(50000.01d)),
                "amount.threshold");
        assertEquals(WorkflowPrecheckRules.WARN, countersign.result);
        assertTrue(countersign.detail.contains("加签"));

        Check atMax = check(WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(500000d)),
                "amount.threshold");
        assertEquals(WorkflowPrecheckRules.WARN, atMax.result);
        assertTrue(atMax.detail.contains("加签"));

        Check overMax = check(WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(500000.01d)),
                "amount.threshold");
        assertEquals(WorkflowPrecheckRules.FAIL, overMax.result);
        assertTrue(overMax.detail.contains("500,000"));
    }

    // ---------- budget.limit ----------

    @Test
    void budgetLimitOverFailWithinPassMissingUnavailable() {
        PrecheckResult over = WorkflowPrecheckRules.evaluate(
                new PrecheckInput().amount(12000d).budgetLimit(10000d));
        assertEquals(WorkflowPrecheckRules.FAIL, check(over, "budget.limit").result);
        assertTrue(check(over, "budget.limit").detail.contains("2,000.00"));

        PrecheckResult within = WorkflowPrecheckRules.evaluate(
                new PrecheckInput().amount(10000d).budgetLimit(10000d));
        assertEquals(WorkflowPrecheckRules.PASS, check(within, "budget.limit").result);

        PrecheckResult absent = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(100d));
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(absent, "budget.limit").result);
        assertTrue(check(absent, "budget.limit").detail.contains("未接入预算科目数据"));
    }

    // ---------- threeway.match ----------

    @Test
    void threewayRequiresTwoValuesAndFailsOnMismatch() {
        PrecheckResult none = WorkflowPrecheckRules.evaluate(new PrecheckInput());
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(none, "threeway.match").result);

        PrecheckResult one = WorkflowPrecheckRules.evaluate(
                new PrecheckInput().threeway(100d, null, null));
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(one, "threeway.match").result);

        PrecheckResult equal = WorkflowPrecheckRules.evaluate(
                new PrecheckInput().threeway(100d, 100d, 100d));
        assertEquals(WorkflowPrecheckRules.PASS, check(equal, "threeway.match").result);

        PrecheckResult mismatch = WorkflowPrecheckRules.evaluate(
                new PrecheckInput().threeway(100d, 101d, null));
        assertEquals(WorkflowPrecheckRules.FAIL, check(mismatch, "threeway.match").result);
        assertTrue(check(mismatch, "threeway.match").detail.contains("不一致"));
    }

    // ---------- split.suspicion ----------

    @Test
    void splitSuspicionRulesAndUnavailable() {
        PrecheckResult noHistory = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(3000d));
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(noHistory, "split.suspicion").result);

        PrecheckResult hit = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(3000d)
                .splitHistory(true, 60000d, 2));
        assertEquals(WorkflowPrecheckRules.WARN, check(hit, "split.suspicion").result);
        assertTrue(check(hit, "split.suspicion").detail.contains("拆分"));

        PrecheckResult lowTotal = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(3000d)
                .splitHistory(true, 10000d, 1));
        assertEquals(WorkflowPrecheckRules.PASS, check(lowTotal, "split.suspicion").result);

        // 累计超标但本单不小额（≥5000），不构成拆分特征
        PrecheckResult largeCurrent = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(8000d)
                .splitHistory(true, 60000d, 3));
        assertEquals(WorkflowPrecheckRules.PASS, check(largeCurrent, "split.suspicion").result);
    }

    // ---------- duplicate.recent ----------

    @Test
    void duplicateRecentRulesAndUnavailable() {
        PrecheckResult unavailable = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(100d));
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(unavailable, "duplicate.recent").result);

        PrecheckResult empty = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(100d).duplicateHistory(true, List.of()));
        assertEquals(WorkflowPrecheckRules.PASS, check(empty, "duplicate.recent").result);

        PrecheckResult hit = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(100d)
                .duplicateHistory(true, List.of(
                        new HistoryMatch("INST-1", "采购电脑", 100d, "RUNNING"))));
        Check dup = check(hit, "duplicate.recent");
        assertEquals(WorkflowPrecheckRules.WARN, dup.result);
        assertTrue(dup.evidence.toMap().get("value") instanceof List<?> list && list.size() == 1);
    }

    // ---------- 黑名单 / 关联方诚实 UNAVAILABLE ----------

    @Test
    void externalDataSourcesAreUnavailableWithoutDataAndFailWhenHit() {
        PrecheckResult absent = WorkflowPrecheckRules.evaluate(new PrecheckInput());
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(absent, "supplier.blacklist").result);
        assertEquals(WorkflowPrecheckRules.UNAVAILABLE, check(absent, "relatedParty").result);
        assertTrue(check(absent, "supplier.blacklist").detail.contains("未接入"));
        assertTrue(check(absent, "relatedParty").detail.contains("未接入"));

        PrecheckResult hit = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .blacklist(true).relatedParty(true));
        assertEquals(WorkflowPrecheckRules.FAIL, check(hit, "supplier.blacklist").result);
        assertEquals(WorkflowPrecheckRules.FAIL, check(hit, "relatedParty").result);

        PrecheckResult clean = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .blacklist(false).relatedParty(false));
        assertEquals(WorkflowPrecheckRules.PASS, check(clean, "supplier.blacklist").result);
        assertEquals(WorkflowPrecheckRules.PASS, check(clean, "relatedParty").result);
    }

    // ---------- 聚合：verdict / score / level ----------

    @Test
    void aggregationVerdictScoreAndCap() {
        // 两条 FAIL + 一条 WARN：60*2 + 20 = 140，封顶 100，BLOCK/HIGH
        PrecheckResult mixed = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(600000d)
                .budgetLimit(100d)
                .duplicateHistory(true, List.of(new HistoryMatch("I1", "t", 600000d, "RUNNING"))));
        assertEquals(WorkflowPrecheckRules.VERDICT_BLOCK, mixed.verdict);
        assertEquals(100, mixed.riskScore);
        assertEquals(WorkflowPrecheckRules.LEVEL_HIGH, mixed.riskLevel);

        // 仅一条 WARN：20 分，LOW（<25）
        PrecheckResult oneWarn = WorkflowPrecheckRules.evaluate(new PrecheckInput().amount(10000d));
        assertEquals(WorkflowPrecheckRules.VERDICT_WARN, oneWarn.verdict);
        assertEquals(20, oneWarn.riskScore);
        assertEquals(WorkflowPrecheckRules.LEVEL_LOW, oneWarn.riskLevel);

        // 两条 WARN：阈值（10,000 元档）+ 近期重复，40 分 MEDIUM
        PrecheckResult twoWarn = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(10000d)
                .duplicateHistory(true, List.of(new HistoryMatch("I9", "采购", 10000d, "RUNNING"))));
        assertEquals(WorkflowPrecheckRules.VERDICT_WARN, twoWarn.verdict);
        assertEquals(40, twoWarn.riskScore);
        assertEquals(WorkflowPrecheckRules.LEVEL_MEDIUM, twoWarn.riskLevel);

        // 全 PASS：0 分 LOW
        PrecheckResult allPass = WorkflowPrecheckRules.evaluate(basePassingInput());
        assertEquals(WorkflowPrecheckRules.VERDICT_PASS, allPass.verdict);
        assertEquals(0, allPass.riskScore);
        assertEquals(WorkflowPrecheckRules.LEVEL_LOW, allPass.riskLevel);
    }

    @Test
    void allUnavailableAggregatesIncompleteUnknownAndRequiredSummary() {
        // 空输入：8 条检查全部 UNAVAILABLE，passCount==0，必须 INCOMPLETE/UNKNOWN，不得输出 PASS/LOW。
        PrecheckResult r = WorkflowPrecheckRules.evaluate(new PrecheckInput());
        assertEquals(8, r.checks.size());
        assertEquals(WorkflowPrecheckRules.VERDICT_INCOMPLETE, r.verdict);
        assertEquals(0, r.riskScore);
        assertEquals(WorkflowPrecheckRules.LEVEL_UNKNOWN, r.riskLevel);

        String summary = r.summary;
        assertTrue(summary.contains("预审未完成"));
        assertTrue(summary.contains("已执行且通过的检查为 0 项"));
        assertTrue(summary.contains("UNAVAILABLE 8 项"));
        assertTrue(summary.contains("不得作为通过依据"));
        assertTrue(summary.contains("补齐金额/表单数据后复审"));

        Map<String, Object> out = r.toMap();
        assertEquals("INCOMPLETE", out.get("verdict"));
        assertEquals("UNKNOWN", out.get("riskLevel"));
        assertEquals(0, out.get("riskScore"));
    }

    @Test
    void incompleteBranchIsNotUsedWhenAtLeastOneCheckPasses() {
        // 即便仍有 UNAVAILABLE，只要存在 PASS 且无 FAIL/WARN，聚合仍为 PASS（INCOMPLETE 仅用于零通过）。
        PrecheckResult r = WorkflowPrecheckRules.evaluate(new PrecheckInput()
                .amount(1000d)
                .splitHistory(true, 0d, 0)
                .duplicateHistory(true, List.of())
                .blacklist(false)
                .relatedParty(false));
        assertEquals(WorkflowPrecheckRules.VERDICT_PASS, r.verdict);
        assertEquals(WorkflowPrecheckRules.LEVEL_LOW, r.riskLevel);
    }

    @Test
    void riskLevelBoundaries() {
        assertEquals(WorkflowPrecheckRules.LEVEL_LOW, WorkflowPrecheckRules.levelOf(24));
        assertEquals(WorkflowPrecheckRules.LEVEL_MEDIUM, WorkflowPrecheckRules.levelOf(25));
        assertEquals(WorkflowPrecheckRules.LEVEL_MEDIUM, WorkflowPrecheckRules.levelOf(59));
        assertEquals(WorkflowPrecheckRules.LEVEL_HIGH, WorkflowPrecheckRules.levelOf(60));
        assertEquals(WorkflowPrecheckRules.LEVEL_HIGH, WorkflowPrecheckRules.levelOf(100));
    }

    // ---------- 证据链与输出结构 ----------

    @Test
    void everyCheckCarriesRuleRefAndEvidenceAndSummaryIsNonBlank() {
        PrecheckResult r = WorkflowPrecheckRules.evaluate(basePassingInput());
        assertEquals(8, r.checks.size());
        for (Check c : r.checks) {
            assertNotNull(c.code);
            assertNotNull(c.name);
            assertNotNull(c.result);
            assertNotNull(c.detail);
            assertNotNull(c.evidence, c.code + " 缺少 evidence");
            assertTrue(c.evidence.ruleRef.startsWith("precheck."), c.code + " ruleRef 前缀错误");
            assertTrue(c.evidence.ruleRef.endsWith(".v1"), c.code + " ruleRef 版本错误");
            Map<String, Object> map = c.toMap();
            assertEquals(c.code, map.get("code"));
            assertEquals(c.result, map.get("result"));
            @SuppressWarnings("unchecked")
            Map<String, Object> ev = (Map<String, Object>) map.get("evidence");
            assertEquals(c.evidence.ruleRef, ev.get("ruleRef"));
        }
        assertNotNull(r.summary);
        assertFalse(r.summary.isBlank());
        assertTrue(r.summary.contains("PASS"));

        Map<String, Object> out = r.toMap();
        assertEquals(r.verdict, out.get("verdict"));
        assertEquals(r.riskScore, out.get("riskScore"));
        assertEquals(r.riskLevel, out.get("riskLevel"));
        assertTrue(out.get("checks") instanceof List<?> list && list.size() == 8);
    }
}
