package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.autoLayout;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.doc;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.node;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.props;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.textNode;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocument;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-11-WP2：修复轮编排单测（错误回喂构造、≤2 轮硬上限、第 1/2 轮可恢复、失败分类、确定性归一化优先）。
 */
@Tag("local")
class StudioAiRepairOrchestratorTest {

    private static ObjectNode invalidPropDocument() {
        ObjectNode document = validDocument();
        ObjectNode text = (ObjectNode) document.get("nodes").get(1);
        ((ObjectNode) text.get("props")).put("text", 123);
        return document;
    }

    private static ObjectNode maliciousDocument() {
        ObjectNode document = validDocument();
        ObjectNode text = (ObjectNode) document.get("nodes").get(1);
        ((ObjectNode) text.get("props")).put("text", "<script>alert(1)</script>");
        return document;
    }

    @Test
    void maxRepairRoundsIsHardcodedTwo() {
        assertEquals(2, StudioAiRepairOrchestrator.MAX_REPAIR_ROUNDS);
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        assertEquals(2, orchestrator.maxRepairRounds());
    }

    @Test
    void validCandidatePassesWithoutCallingModel() {
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(validDocument(), feedback -> {
            calls.incrementAndGet();
            return validDocument();
        });
        assertTrue(outcome.ok());
        assertEquals(RepairOutcome.Status.SUCCEEDED, outcome.status());
        assertFalse(outcome.repaired());
        assertEquals(0, outcome.roundsUsed());
        assertEquals(0, calls.get());
        assertTrue(outcome.rounds().isEmpty());
        assertNotNull(outcome.document());
        assertTrue(outcome.validation().ok());
    }

    @Test
    void deterministicNormalizationFixesWithoutModelRound() {
        ObjectNode root = autoLayout(node("frame_root", "frame", 0, 0, 800, 600), "vertical");
        ObjectNode child = textNode("txt_1", "frame_root", 120, 80, 200, 40, "hi");
        props(child, "extra", "x");
        ObjectNode candidate = doc(root, child);
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(candidate, feedback -> {
            calls.incrementAndGet();
            return candidate;
        });
        assertTrue(outcome.ok(), outcome.validation().issues().toString());
        assertFalse(outcome.repaired());
        assertEquals(0, outcome.roundsUsed());
        assertEquals(0, calls.get(), "确定性归一化可修复时不应调用模型修复轮");
        assertTrue(outcome.validation().hasNormalization(StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED));
        assertEquals(0.0, outcome.document().get("nodes").get(1).get("left").doubleValue());
    }

    @Test
    void repairRecoversInRoundOneWithStructuredFeedback() {
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        List<RepairFeedback> feedbacks = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(invalidPropDocument(), feedback -> {
            feedbacks.add(feedback);
            calls.incrementAndGet();
            return validDocument();
        });
        assertTrue(outcome.ok(), outcome.validation().issues().toString());
        assertEquals(RepairOutcome.Status.SUCCEEDED, outcome.status());
        assertTrue(outcome.repaired());
        assertEquals(1, outcome.roundsUsed());
        assertEquals(1, calls.get());
        assertEquals(1, outcome.rounds().size());
        assertTrue(outcome.rounds().get(0).succeeded());
        assertNull(outcome.failureCategory());

        RepairFeedback feedback = feedbacks.get(0);
        assertEquals(1, feedback.round());
        assertEquals(2, feedback.maxRounds());
        assertFalse(feedback.errors().isEmpty());
        assertTrue(feedback.errors().stream().anyMatch(i -> "PROP_TYPE".equals(i.code())));
        assertEquals(2, feedback.toDriverJson().get("maxRounds").asInt());
        assertEquals(1, feedback.toDriverJson().get("round").asInt());
        JsonNode driverError = feedback.toDriverJson().get("errors").get(0);
        assertTrue(driverError.has("path"));
        assertTrue(driverError.has("code"));
        assertTrue(driverError.has("message"));
        assertTrue(driverError.has("hint"));
        assertTrue(driverError.has("severity"));
        assertTrue(driverError.has("category"));
        String prompt = feedback.toPromptText();
        assertTrue(prompt.contains("PROP_TYPE"), prompt);
        assertTrue(prompt.contains("$.nodes[1].props.text"), prompt);
        assertTrue(prompt.contains("不得放宽"), prompt);
        assertEquals(1, feedback.toRepairEventData().get("round"));
        assertTrue(feedback.toRepairEventData().get("errors") instanceof List<?>);
    }

    @Test
    void repairRecoversInRoundTwo() {
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        List<Integer> seenRounds = new ArrayList<>();
        RepairOutcome outcome = orchestrator.repair(invalidPropDocument(), feedback -> {
            seenRounds.add(feedback.round());
            if (feedback.round() == 1) {
                // 第一轮仍未修好（换一个错误）
                ObjectNode stillInvalid = validDocument();
                ((ObjectNode) stillInvalid.get("nodes").get(1).get("props")).put("text", true);
                return stillInvalid;
            }
            return validDocument();
        });
        assertTrue(outcome.ok(), outcome.validation().issues().toString());
        assertTrue(outcome.repaired());
        assertEquals(2, outcome.roundsUsed());
        assertEquals(List.of(1, 2), seenRounds);
        assertEquals(2, outcome.rounds().size());
        assertFalse(outcome.rounds().get(0).succeeded());
        assertEquals(FailureCategory.PROP_TYPE, outcome.rounds().get(0).failureCategory());
        assertTrue(outcome.rounds().get(1).succeeded());
    }

    @Test
    void repairFailsAfterTwoRoundsWithExhaustedClassification() {
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(invalidPropDocument(), feedback -> {
            calls.incrementAndGet();
            return invalidPropDocument();
        });
        assertFalse(outcome.ok());
        assertEquals(RepairOutcome.Status.FAILED, outcome.status());
        assertEquals(2, calls.get(), "修复轮硬上限 2：不得发起第 3 轮");
        assertEquals(2, outcome.roundsUsed());
        assertEquals(2, outcome.maxRounds());
        assertEquals(FailureCategory.REPAIR_EXHAUSTED, outcome.failureCategory());
        assertEquals(FailureCategory.PROP_TYPE, outcome.underlyingFailureCategory());
        assertEquals("REPAIR_ROUNDS_EXCEEDED", outcome.failureCode());
        assertFalse(outcome.retryable());
        assertEquals(2, outcome.rounds().size());
        assertFalse(outcome.validation().ok());
        assertTrue(outcome.validation().errors().stream().anyMatch(i -> "PROP_TYPE".equals(i.code())));
        assertNotNull(outcome.document());
    }

    @Test
    void proposalUnavailableStopsAndMarksRetryable() {
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(invalidPropDocument(), feedback -> {
            calls.incrementAndGet();
            return null;
        });
        assertFalse(outcome.ok());
        assertEquals(1, calls.get());
        assertEquals(1, outcome.roundsUsed());
        assertEquals(FailureCategory.REPAIR_EXHAUSTED, outcome.failureCategory());
        assertEquals(FailureCategory.PROP_TYPE, outcome.underlyingFailureCategory());
        assertEquals("REPAIR_PROPOSAL_UNAVAILABLE", outcome.failureCode());
        assertTrue(outcome.retryable());
        assertFalse(outcome.rounds().get(0).proposalProvided());
        assertFalse(outcome.validation().errors().isEmpty());
    }

    @Test
    void maliciousOutputIsNeverAutoFixedByNormalization() {
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(StudioAiValidationTestSupport.validator());
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(maliciousDocument(), feedback -> {
            calls.incrementAndGet();
            assertTrue(feedback.errors().stream().anyMatch(i -> "SCRIPT_INJECTION".equals(i.code())));
            return maliciousDocument();
        });
        assertFalse(outcome.ok());
        assertEquals(2, calls.get());
        assertEquals(FailureCategory.REPAIR_EXHAUSTED, outcome.failureCategory());
        assertEquals(FailureCategory.SCRIPT_INJECTION, outcome.underlyingFailureCategory());
        assertFalse(outcome.validation().ok());
        assertTrue(outcome.validation().errors().stream().anyMatch(i -> "SCRIPT_INJECTION".equals(i.code())));
    }

    @Test
    void buildFeedbackUsesCurrentResultErrors() {
        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator();
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(validator);
        StudioAiValidationResult result = validator.validate(invalidPropDocument());
        assertFalse(result.ok());
        RepairFeedback feedback = orchestrator.buildFeedback(invalidPropDocument(), result, 2);
        assertEquals(2, feedback.round());
        assertEquals(2, feedback.maxRounds());
        assertEquals(result.errors().size(), feedback.errors().size());
        assertTrue(feedback.toDriverJson().get("errors").size() > 0);
    }

    private static void assertNull(Object value) {
        assertTrue(value == null, "期望为 null，实际: " + value);
    }
}
