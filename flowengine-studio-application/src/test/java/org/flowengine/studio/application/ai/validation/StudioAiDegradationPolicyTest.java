package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.childNode;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.doc;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.node;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.textNode;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocument;
import static org.flowengine.studio.application.ai.validation.StudioAiValidationTestSupport.validDocumentWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-11-WP2：部分成功降级策略单测（保留合法可预览节点 + 错误卡不丢错误 + 可选重试标记）。
 */
@Tag("local")
class StudioAiDegradationPolicyTest {

    private static StudioAiDegradationPolicy policy() {
        return new StudioAiDegradationPolicy(new InMemoryStudioAiValidationMetrics());
    }

    @Test
    void validDocumentIsNotDegraded() {
        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator();
        StudioAiValidationResult validation = validator.validate(validDocument());
        assertTrue(validation.ok());
        StudioAiDegradationResult result = policy().degrade(validDocument(), validation);
        assertFalse(result.degraded());
        assertFalse(result.partial());
        assertFalse(result.retryable());
        assertEquals(2, result.previewableNodes().size());
        assertTrue(result.errors().isEmpty());
        assertNotNull(result.previewDocument());
        assertEquals(2, result.previewDocument().get("nodes").size());
        assertTrue(result.hasPreview());
    }

    @Test
    void partialSuccessKeepsValidNodesAndRetainsEveryError() {
        ObjectNode badText = textNode("txt_2", "frame_root", 16, 70, 200, 40, "<script>alert(1)</script>");
        ObjectNode candidate = validDocumentWith(badText);
        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator();
        StudioAiValidationResult validation = validator.validate(candidate);
        assertFalse(validation.ok());
        List<StudioAiValidationIssue> originalIssues = validation.issues();
        assertTrue(originalIssues.stream().anyMatch(i -> "SCRIPT_INJECTION".equals(i.code())));

        StudioAiDegradationResult result = policy().degrade(candidate, validation);
        assertTrue(result.degraded());
        assertTrue(result.partial());
        assertTrue(result.retryable());
        assertTrue(result.hasPreview());
        assertEquals(2, result.previewableNodes().size());
        List<String> ids = result.previewableNodes().stream()
                .map(n -> n.get("id").textValue())
                .toList();
        assertEquals(List.of("frame_root", "txt_1"), ids);
        // 错误卡完整保留校验器问题（不静默丢错误）
        assertTrue(result.errors().size() >= originalIssues.size());
        for (StudioAiValidationIssue issue : originalIssues) {
            assertTrue(result.errors().stream().anyMatch(e -> e.path().equals(issue.path())
                            && e.code().equals(issue.code())
                            && e.message().equals(issue.message())
                            && e.severity().equals(issue.severity())),
                    "降级结果缺少原始问题: " + issue);
        }
        assertEquals(FailureCategory.SCRIPT_INJECTION, result.failureCategory());
        JsonNode previewNodes = result.previewDocument().get("nodes");
        assertEquals(2, previewNodes.size());
        for (JsonNode node : previewNodes) {
            assertFalse("txt_2".equals(node.get("id").textValue()));
        }
    }

    @Test
    void droppedParentCascadesAndIsExplainedInErrors() {
        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode invalidParent = childNode("panel_1", "frame", "frame_root", 10, 10, 400, 400);
        invalidParent.put("name", "<script>alert(1)</script>");
        ObjectNode child = textNode("txt_child", "panel_1", 20, 20, 100, 40, "child");
        ObjectNode candidate = doc(root, invalidParent, child);

        StudioAiOutputValidator validator = StudioAiValidationTestSupport.validator();
        StudioAiValidationResult validation = validator.validate(candidate);
        assertFalse(validation.ok());

        StudioAiDegradationResult result = policy().degrade(candidate, validation);
        assertTrue(result.degraded());
        assertTrue(result.partial());
        assertEquals(1, result.previewableNodes().size());
        assertEquals("frame_root", result.previewableNodes().get(0).get("id").textValue());
        // 原始错误仍在
        assertTrue(result.errors().stream().anyMatch(i -> "SCRIPT_INJECTION".equals(i.code())
                && i.path().startsWith("$.nodes[1]")));
        // 连带移除的子节点有显式说明，不静默消失
        StudioAiValidationIssue dropIssue = result.errors().stream()
                .filter(i -> "NODE_DROPPED_PARENT_INVALID".equals(i.code()))
                .findFirst().orElse(null);
        assertNotNull(dropIssue, result.errors().toString());
        assertEquals("$.nodes[2]", dropIssue.path());
        assertEquals(FailureCategory.REFERENCE_INVALID, dropIssue.category());
        assertEquals(StudioAiValidationIssue.SEVERITY_ERROR, dropIssue.severity());
    }

    @Test
    void retryableDependsOnRemainingRepairRounds() {
        ObjectNode badText = textNode("txt_2", "frame_root", 16, 70, 200, 40, "<script>alert(1)</script>");
        ObjectNode candidate = validDocumentWith(badText);
        StudioAiValidationResult validation = StudioAiValidationTestSupport.validator().validate(candidate);
        StudioAiDegradationPolicy policy = policy();

        assertTrue(policy.degrade(candidate, validation, 0).retryable());
        assertTrue(policy.degrade(candidate, validation, 1).retryable());
        assertFalse(policy.degrade(candidate, validation, 2).retryable());
        assertFalse(policy.degrade(validDocument(), StudioAiValidationTestSupport.validator().validate(validDocument()),
                0).retryable());
    }

    @Test
    void filtersInvalidDocumentLevelItemsButKeepsErrors() {
        ObjectNode candidate = validDocument();
        ArrayNode dataSources = candidate.putArray("dataSources");
        dataSources.addObject().put("id", "ds_ok");
        dataSources.addObject().put("id", "ds_ok");
        StudioAiValidationResult validation = StudioAiValidationTestSupport.validator().validate(candidate);
        assertFalse(validation.ok());
        assertTrue(validation.errors().stream().anyMatch(i -> "DUPLICATE_DATASOURCE_ID".equals(i.code())));

        StudioAiDegradationResult result = policy().degrade(candidate, validation);
        assertTrue(result.degraded());
        assertTrue(result.partial());
        assertEquals(2, result.previewableNodes().size());
        JsonNode previewDataSources = result.previewDocument().get("dataSources");
        assertEquals(1, previewDataSources.size());
        assertEquals("ds_ok", previewDataSources.get(0).get("id").textValue());
        assertTrue(result.errors().stream().anyMatch(i -> "DUPLICATE_DATASOURCE_ID".equals(i.code())));
    }

    @Test
    void allInvalidNodesProducesEmptyPreviewButKeepsErrors() {
        ObjectNode onlyBad = node("bad_1", "text", 0, 0, 100, 100);
        ((ObjectNode) onlyBad.get("props")).put("text", "<script>alert(1)</script>");
        ObjectNode candidate = doc(onlyBad);
        StudioAiValidationResult validation = StudioAiValidationTestSupport.validator().validate(candidate);
        assertFalse(validation.ok());

        StudioAiDegradationResult result = policy().degrade(candidate, validation);
        assertTrue(result.degraded());
        assertFalse(result.partial());
        assertFalse(result.hasPreview());
        assertTrue(result.previewableNodes().isEmpty());
        assertFalse(result.errors().isEmpty());
        assertTrue(result.errors().stream().anyMatch(i -> "SCRIPT_INJECTION".equals(i.code())));
    }

    @Test
    void emptyDocumentDegradationRetainsEmptyDocumentError() {
        ObjectNode empty = doc();
        StudioAiValidationResult validation = StudioAiValidationTestSupport.validator().validate(empty);
        assertFalse(validation.ok());
        StudioAiDegradationResult result = policy().degrade(empty, validation);
        assertTrue(result.degraded());
        assertFalse(result.partial());
        assertTrue(result.retryable());
        assertTrue(result.errors().stream().anyMatch(i -> "EMPTY_DOCUMENT".equals(i.code())));
    }
}
