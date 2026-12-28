package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocument;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocumentWith;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.textNode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-11-WP2：失败分类与轻量指标埋点单测（内存计数 + 默认日志，无新增依赖）。
 */
@Tag("local")
class StudioAiValidationMetricsTest {

    private static ObjectNode invalidPropDocument() {
        ObjectNode document = validDocument();
        ObjectNode text = (ObjectNode) document.get("nodes").get(1);
        ((ObjectNode) text.get("props")).put("text", 123);
        return document;
    }

    private static ObjectNode scriptDocument() {
        ObjectNode bad = textNode("txt_2", "frame_root", 16, 70, 200, 40, "<script>alert(1)</script>");
        return validDocumentWith(bad);
    }

    @Test
    void validatorCountsTotalOkFailedAndIssueCategories() {
        InMemoryStudioAiValidationMetrics metrics = new InMemoryStudioAiValidationMetrics();
        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator(
                StudioAiValidationLimits.defaults(), metrics);

        validator.validate(validDocument());
        assertEquals(1, metrics.counter("validation.total"));
        assertEquals(1, metrics.counter("validation.ok"));
        assertEquals(0, metrics.counter("validation.failed"));

        validator.validate(scriptDocument());
        validator.validate(invalidPropDocument());
        assertEquals(3, metrics.counter("validation.total"));
        assertEquals(1, metrics.counter("validation.ok"));
        assertEquals(2, metrics.counter("validation.failed"));
        assertTrue(metrics.counter("validation.issue.SCRIPT_INJECTION") >= 1);
        assertTrue(metrics.counter("validation.issue.PROP_TYPE") >= 1);
        assertTrue(metrics.snapshot().containsKey("validation.issue.SCRIPT_INJECTION"));
        assertEquals(metrics.counter("validation.total"), metrics.snapshot().get("validation.total"));
    }

    @Test
    void repairMetricsRecordRoundsAndOutcome() {
        InMemoryStudioAiValidationMetrics metrics = new InMemoryStudioAiValidationMetrics();
        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator(
                StudioAiValidationLimits.defaults(), metrics);
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(validator, metrics);
        AtomicInteger calls = new AtomicInteger();
        RepairOutcome outcome = orchestrator.repair(invalidPropDocument(), feedback -> {
            calls.incrementAndGet();
            return validDocument();
        });
        assertTrue(outcome.ok());
        assertEquals(1, calls.get());
        assertEquals(1, metrics.counter("repair.total"));
        assertEquals(1, metrics.counter("repair.succeeded"));
        assertEquals(1, metrics.counter("repair.round.total"));
        assertEquals(1, metrics.counter("repair.round.1"));
        assertEquals(1, metrics.counter("repair.round.success"));
        assertEquals(1, metrics.counter("repair.rounds.used.1"));
        assertEquals(2, metrics.counter("validation.total"));
        assertEquals(1, metrics.counter("validation.failed"));
        assertEquals(1, metrics.counter("validation.ok"));
        assertTrue(metrics.counter("validation.issue.PROP_TYPE") >= 1);
    }

    @Test
    void repairExhaustedMetricsRecordFailureClassification() {
        InMemoryStudioAiValidationMetrics metrics = new InMemoryStudioAiValidationMetrics();
        StudioAiRepairOrchestrator orchestrator = new StudioAiRepairOrchestrator(
                StudioAiValidationTestSupport.validator(StudioAiValidationLimits.defaults(), metrics), metrics);
        RepairOutcome outcome = orchestrator.repair(invalidPropDocument(), feedback -> invalidPropDocument());
        assertFalse(outcome.ok());
        assertEquals(FailureCategory.REPAIR_EXHAUSTED, outcome.failureCategory());
        assertEquals(1, metrics.counter("repair.total"));
        assertEquals(1, metrics.counter("repair.failed"));
        assertEquals(1, metrics.counter("repair.failure.REPAIR_EXHAUSTED"));
        assertEquals(2, metrics.counter("repair.round.total"));
        assertEquals(2, metrics.counter("repair.round.failed"));
        assertEquals(1, metrics.counter("repair.round.1"));
        assertEquals(1, metrics.counter("repair.round.2"));
        assertEquals(1, metrics.counter("repair.rounds.used.2"));
    }

    @Test
    void degradationMetricsRecordPartialAndRetryable() {
        InMemoryStudioAiValidationMetrics metrics = new InMemoryStudioAiValidationMetrics();
        StudioAiDegradationPolicy policy = new StudioAiDegradationPolicy(metrics);
        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator(
                StudioAiValidationLimits.defaults(), new InMemoryStudioAiValidationMetrics());
        ObjectNode candidate = scriptDocument();
        StudioAiValidationResult validation = validator.validate(candidate);

        StudioAiDegradationResult first = policy.degrade(candidate, validation, 0);
        assertTrue(first.partial());
        assertTrue(first.retryable());
        assertEquals(1, metrics.counter("degradation.total"));
        assertEquals(1, metrics.counter("degradation.partial"));
        assertEquals(1, metrics.counter("degradation.retryable"));

        StudioAiDegradationResult exhausted = policy.degrade(candidate, validation, 2);
        assertTrue(exhausted.partial());
        assertFalse(exhausted.retryable());
        assertEquals(2, metrics.counter("degradation.total"));
        assertEquals(2, metrics.counter("degradation.partial"));
        assertEquals(1, metrics.counter("degradation.retryable"));
    }

    @Test
    void noopMetricsDoNotRecordAnything() {
        StudioAiValidationMetrics noop = StudioAiValidationMetrics.noop();
        noop.recordValidation(StudioAiValidationTestSupport.validator().validate(validDocument()));
        noop.recordRepairRound(1, true, null);
        noop.recordDegradation(true, true);
        assertEquals(0, noop.counter("validation.total"));
        assertTrue(noop.snapshot().isEmpty());
    }
}
