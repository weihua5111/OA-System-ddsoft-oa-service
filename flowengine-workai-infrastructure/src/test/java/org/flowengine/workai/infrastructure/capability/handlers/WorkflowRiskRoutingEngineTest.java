package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * W3 {@link WorkflowRiskRoutingEngine} 纯规则单测：分档边界、加权封顶、路径形态、
 * crossOrg/urgent、直通资格与拦截原因、确定性抽检。不依赖 Spring/数据库。
 */
@Tag("dev")
@Tag("local")
class WorkflowRiskRoutingEngineTest {

    private final WorkflowRiskRoutingEngine.Policy policy = WorkflowRiskRoutingEngine.Policy.defaults();

    // ==================== 金额分档边界（契约 §2.4） ====================

    @Test
    void amountScoreBandsAndNullDefault() {
        assertEquals(0, WorkflowRiskRoutingEngine.amountScore(null));
        assertEquals(0, WorkflowRiskRoutingEngine.amountScore(0d));
        assertEquals(0, WorkflowRiskRoutingEngine.amountScore(3000d));
        assertEquals(20, WorkflowRiskRoutingEngine.amountScore(3000.01d));
        assertEquals(20, WorkflowRiskRoutingEngine.amountScore(20000d));
        assertEquals(45, WorkflowRiskRoutingEngine.amountScore(20000.01d));
        assertEquals(45, WorkflowRiskRoutingEngine.amountScore(100000d));
        assertEquals(70, WorkflowRiskRoutingEngine.amountScore(100000.01d));
        assertEquals(70, WorkflowRiskRoutingEngine.amountScore(1_000_000d));
    }

    @Test
    void weightedComponentsAndCapAt100() {
        assertEquals(0d, WorkflowRiskRoutingEngine.riskComponent(null));
        assertEquals(30d, WorkflowRiskRoutingEngine.riskComponent(100d));
        assertEquals(0d, WorkflowRiskRoutingEngine.historyComponent(null));
        assertEquals(20d, WorkflowRiskRoutingEngine.historyComponent(1d));
        // 70(金额) + 30(风险) + 20(历史) = 120 → 封顶 100
        assertEquals(100d, WorkflowRiskRoutingEngine.totalScore(150000d, 100d, 1d));
        // 缺省项按 0
        assertEquals(20d, WorkflowRiskRoutingEngine.totalScore(5000d, null, null));
        // 入参越界钳制
        assertEquals(30d, WorkflowRiskRoutingEngine.riskComponent(999d));
        assertEquals(20d, WorkflowRiskRoutingEngine.historyComponent(5d));
    }

    @Test
    void levelBoundaries() {
        assertEquals("LOW", WorkflowRiskRoutingEngine.levelOf(0d));
        assertEquals("LOW", WorkflowRiskRoutingEngine.levelOf(24.99d));
        assertEquals("MEDIUM", WorkflowRiskRoutingEngine.levelOf(25d));
        assertEquals("MEDIUM", WorkflowRiskRoutingEngine.levelOf(59.99d));
        assertEquals("HIGH", WorkflowRiskRoutingEngine.levelOf(60d));
        assertEquals("HIGH", WorkflowRiskRoutingEngine.levelOf(100d));
    }

    // ==================== 评估与资格 ====================

    @Test
    void lowEligibleProducesAutoFirstNode() {
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                1000d, 0d, 0d, false, false, policy);
        assertEquals("LOW", r.getRiskLevel());
        assertTrue(r.isAutoApproveEligible());
        assertTrue(r.getBlockReasons().isEmpty());
        assertEquals(1, r.getPath().size());
        Map<String, Object> first = r.getPath().get(0);
        assertEquals("低风险直通", first.get("node"));
        assertEquals("policy_engine", first.get("assigneeRole"));
        assertEquals("AUTO", first.get("mode"));
        assertTrue(first.containsKey("reason"));
        assertTrue(first.containsKey("ruleRef"));
    }

    @Test
    void lowButOverThresholdKeepsManualPathAndBlocks() {
        // 5000 元金额分 20，总分 20 仍为 LOW，但超过 3000 直通阈值
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                5000d, null, null, false, false, policy);
        assertEquals("LOW", r.getRiskLevel());
        assertFalse(r.isAutoApproveEligible());
        assertTrue(r.getBlockReasons().contains("AMOUNT_OVER_THRESHOLD"));
        assertEquals("SINGLE", r.getPath().get(0).get("mode"));
        assertEquals("dept_leader", r.getPath().get(0).get("assigneeRole"));
    }

    @Test
    void missingAmountBlocksWithCode() {
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                null, 0d, 0d, false, false, policy);
        assertEquals("LOW", r.getRiskLevel());
        assertFalse(r.isAutoApproveEligible());
        assertTrue(r.getBlockReasons().contains("AMOUNT_MISSING"));
        assertFalse(r.getBlockReasonDetails().isEmpty());
        assertEquals("AMOUNT_MISSING", r.getBlockReasonDetails().get(0).get("code"));
        assertTrue(String.valueOf(r.getBlockReasonDetails().get(0).get("ruleRef")).startsWith("route."));
    }

    @Test
    void mediumPathHasTwoSingleNodesAndRiskBlock() {
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                25000d, null, null, false, false, policy);
        assertEquals("MEDIUM", r.getRiskLevel());
        assertEquals(2, r.getPath().size());
        assertEquals("dept_leader", r.getPath().get(0).get("assigneeRole"));
        assertEquals("finance_review", r.getPath().get(1).get("assigneeRole"));
        assertEquals("SINGLE", r.getPath().get(1).get("mode"));
        assertTrue(r.getBlockReasons().contains("RISK_NOT_LOW"));
        assertTrue(r.getBlockReasons().contains("AMOUNT_OVER_THRESHOLD"));
    }

    @Test
    void highPathHasThreeNodesWithCountersign() {
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                150000d, null, null, false, false, policy);
        assertEquals("HIGH", r.getRiskLevel());
        assertEquals(3, r.getPath().size());
        assertEquals("dept_leader", r.getPath().get(0).get("assigneeRole"));
        assertEquals("finance_review", r.getPath().get(1).get("assigneeRole"));
        assertEquals("legal_risk", r.getPath().get(2).get("assigneeRole"));
        assertEquals("COUNTERSIGN", r.getPath().get(2).get("mode"));
        assertTrue(r.getBlockReasons().contains("RISK_NOT_LOW"));
    }

    @Test
    void crossOrgForcesHighPathEvenWhenScoreLow() {
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                1000d, 0d, 0d, true, false, policy);
        assertEquals("LOW", r.getRiskLevel(), "分数仍为 LOW，但路径按 crossOrg 升级");
        assertFalse(r.isAutoApproveEligible());
        assertTrue(r.getBlockReasons().contains("CROSS_ORG"));
        assertEquals(3, r.getPath().size());
        assertEquals("COUNTERSIGN", r.getPath().get(2).get("mode"));
    }

    @Test
    void urgentHalvesSlaHours() {
        List<Map<String, Object>> normal = WorkflowRiskRoutingEngine.buildPath(
                "HIGH", false, false, false, false);
        List<Map<String, Object>> urgent = WorkflowRiskRoutingEngine.buildPath(
                "HIGH", false, true, false, false);
        assertEquals(24d, normal.get(0).get("slaHours"));
        assertEquals(12d, urgent.get(0).get("slaHours"));
        assertEquals(48d, normal.get(2).get("slaHours"));
        assertEquals(24d, urgent.get(2).get("slaHours"));
        assertTrue(String.valueOf(urgent.get(0).get("ruleRef")).contains("urgent"));
    }

    @Test
    void sampledEligiblePathAppendsReviewNode() {
        List<Map<String, Object>> unsampled = WorkflowRiskRoutingEngine.buildApplyPath(
                "LOW", false, false, true, false);
        assertEquals(1, unsampled.size());
        assertEquals("AUTO", unsampled.get(0).get("mode"));

        List<Map<String, Object>> sampled = WorkflowRiskRoutingEngine.buildApplyPath(
                "LOW", false, false, true, true);
        assertEquals(2, sampled.size());
        assertEquals("AUTO", sampled.get(0).get("mode"));
        assertEquals("sampling_reviewer", sampled.get(1).get("assigneeRole"));
        assertEquals("SINGLE", sampled.get(1).get("mode"));
    }

    @Test
    void disabledPolicyBlocksEligibility() {
        WorkflowRiskRoutingEngine.Policy disabled = new WorkflowRiskRoutingEngine.Policy(
                false, "*", 3000d, 0.1d, 24, "smart-route-v1");
        WorkflowRiskRoutingEngine.Result r = WorkflowRiskRoutingEngine.evaluate(
                100d, null, null, false, false, disabled);
        assertFalse(r.isAutoApproveEligible());
        assertTrue(r.getBlockReasons().contains("POLICY_DISABLED"));
    }

    @Test
    void customThresholdOverridesDefault() {
        WorkflowRiskRoutingEngine.Policy strict = new WorkflowRiskRoutingEngine.Policy(
                true, "*", 1000d, 0.1d, 24, "smart-route-v1");
        assertTrue(WorkflowRiskRoutingEngine.blockReasons(900d, "LOW", false, strict).isEmpty());
        assertTrue(WorkflowRiskRoutingEngine.blockReasons(2000d, "LOW", false, strict)
                .contains("AMOUNT_OVER_THRESHOLD"));
    }

    // ==================== 确定性抽检 ====================

    @Test
    void samplingIsDeterministicAndRateBounded() {
        String taskId = "TASK-123456";
        boolean first = WorkflowRiskRoutingEngine.isSampled(taskId, 0.10d);
        assertEquals(first, WorkflowRiskRoutingEngine.isSampled(taskId, 0.10d));
        assertFalse(WorkflowRiskRoutingEngine.isSampled(taskId, 0d));
        assertTrue(WorkflowRiskRoutingEngine.isSampled(taskId, 1d));
        assertFalse(WorkflowRiskRoutingEngine.isSampled(null, 0.5d));
        // 同一 taskId 在 0.1 与 0.2 率下：命中 0.1 必然命中 0.2（桶比较单调）
        if (WorkflowRiskRoutingEngine.isSampled(taskId, 0.10d)) {
            assertTrue(WorkflowRiskRoutingEngine.isSampled(taskId, 0.20d));
        }
    }
}
