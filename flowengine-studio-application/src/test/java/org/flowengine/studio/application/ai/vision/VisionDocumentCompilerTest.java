package org.flowengine.studio.application.ai.vision;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.validation.RepairProposalPort;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-21 WP2 校验修复验收：
 * 合法节点经 AI-11 + Catalog + UI Document v2 严格编译；不安全输出被拦截；
 * 修复提议修正后重新严格编译成功（≤2 轮）；修复耗尽返回结构化错误不静默丢错。
 */
@Tag("local")
class VisionDocumentCompilerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final VisionDocumentCompiler compiler =
            new VisionDocumentCompiler(new StrictGenerationValidatorAdapter());

    private static AiGeneratedNode textNode(String id, String text) {
        return new AiGeneratedNode(id, "text", null, "文本", 40, 40, 240, 40, 0,
                Map.of("color", "#1f2937"), Map.of("text", text));
    }

    private static JsonNode fixedTextDocument(String id, String text) {
        ObjectNode root = MAPPER.createObjectNode();
        ArrayNode nodes = root.putArray("nodes");
        ObjectNode node = nodes.addObject();
        node.put("id", id);
        node.put("type", "text");
        node.putNull("parentId");
        node.put("name", "文本");
        node.put("left", 40);
        node.put("top", 40);
        node.put("width", 240);
        node.put("height", 40);
        node.put("rotate", 0);
        ObjectNode style = node.putObject("style");
        style.put("color", "#1f2937");
        ObjectNode props = node.putObject("props");
        props.put("text", text);
        return root;
    }

    @Test
    void validNodesCompileToUiDocumentV2() {
        VisionDocumentCompiler.CompileOutcome outcome =
                compiler.compile(List.of(textNode("v-1", "订单管理")), null);

        assertTrue(outcome.ok(), () -> "合法节点应编译通过: " + outcome.errors());
        assertEquals(1, outcome.nodes().size());
        assertEquals(0, outcome.repairRounds());
        assertFalse(outcome.repaired());
        assertNotNull(outcome.compiledDocument());
        assertEquals(1, outcome.compiledDocument().path("nodes").size());
    }

    @Test
    void unsafeOutputIsRejectedWithoutRepairPort() {
        VisionDocumentCompiler.CompileOutcome outcome = compiler.compile(
                List.of(textNode("v-2", "<script>alert(1)</script>")), null);

        assertFalse(outcome.ok(), "含脚本的输出必须被 AI-11 拦截");
        assertFalse(outcome.errors().isEmpty());
        assertEquals("VALIDATION_FAILED", outcome.failureCode());
        assertTrue(outcome.repairProposalUnavailable(), "未提供修复端口时标记不可用");
    }

    @Test
    void repairProposalFixesViolationAndRecompiles() {
        AtomicInteger calls = new AtomicInteger();
        RepairProposalPort repairPort = feedback -> {
            calls.incrementAndGet();
            assertFalse(feedback.errors().isEmpty(), "修复提议应拿到结构化错误回喂");
            return fixedTextDocument("v-3", "安全文本");
        };

        VisionDocumentCompiler.CompileOutcome outcome = compiler.compile(
                List.of(textNode("v-3", "<script>alert(1)</script>")), repairPort);

        assertTrue(outcome.ok(), () -> "修复后的合法候选应重新通过严格编译: " + outcome.errors());
        assertTrue(outcome.repaired());
        assertEquals(1, outcome.repairRounds());
        assertEquals(1, calls.get());
        assertEquals("安全文本", outcome.nodes().get(0).props().get("text"));
        assertNotNull(outcome.compiledDocument());
    }

    @Test
    void exhaustedRepairReturnsStructuredErrors() {
        AtomicInteger calls = new AtomicInteger();
        RepairProposalPort badPort = feedback -> {
            calls.incrementAndGet();
            return fixedTextDocument("v-4", "<script>alert(1)</script>");
        };

        VisionDocumentCompiler.CompileOutcome outcome = compiler.compile(
                List.of(textNode("v-4", "<script>alert(1)</script>")), badPort);

        assertFalse(outcome.ok());
        assertEquals(2, outcome.repairRounds(), "AI-11 修复轮上限为 2");
        assertEquals(2, calls.get());
        assertEquals("VALIDATION_FAILED", outcome.failureCode());
        assertFalse(outcome.errors().isEmpty());
        assertTrue(outcome.errors().stream().anyMatch(e -> e.contains("UNSAFE") || e.contains("script")
                || e.contains("<script") || e.contains("安全")), "错误应保留脱敏后的结构化原因: " + outcome.errors());
    }
}
