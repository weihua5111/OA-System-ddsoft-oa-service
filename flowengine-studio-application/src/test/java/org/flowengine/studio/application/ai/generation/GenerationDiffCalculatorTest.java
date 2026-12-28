package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Diff 计算验收：added / updated / removed 与 replace 语义摘要。
 * 20261227-chenweihua
 */
@Tag("local")
class GenerationDiffCalculatorTest {

    @Test
    void computesAddedUpdatedRemovedAgainstExistingPageContent() {
        String existing = "{\"nodes\":["
                + "{\"id\":\"same\",\"type\":\"text\",\"name\":\"标题\",\"left\":10,\"top\":20,\"width\":100,\"height\":30,"
                + "\"rotate\":0,\"style\":{\"color\":\"#111827\"},\"props\":{\"text\":\"旧文本\"}},"
                + "{\"id\":\"changed\",\"type\":\"text\",\"name\":\"说明\",\"left\":0,\"top\":0,\"width\":100,\"height\":30,"
                + "\"rotate\":0,\"style\":{},\"props\":{\"text\":\"旧\"}},"
                + "{\"id\":\"gone\",\"type\":\"rect\",\"name\":\"矩形\",\"left\":0,\"top\":0,\"width\":50,\"height\":50,"
                + "\"rotate\":0,\"style\":{},\"props\":{}}]}";
        List<AiGeneratedNode> generated = List.of(
                new AiGeneratedNode("same", "text", null, "标题", 10, 20, 100, 30, 0,
                        Map.of("color", "#111827"), Map.of("text", "旧文本")),
                new AiGeneratedNode("changed", "text", null, "说明", 0, 0, 100, 30, 0,
                        Map.of(), Map.of("text", "新")),
                new AiGeneratedNode("fresh", "button", null, "按钮", 0, 0, 120, 32, 0,
                        Map.of(), Map.of("text", "提交")));

        GenerationDiff diff = GenerationDiffCalculator.diff(generated, existing);

        assertEquals(List.of("fresh"), diff.added());
        assertEquals(List.of("changed"), diff.updated());
        assertEquals(List.of("gone"), diff.removed());
        assertEquals(1, diff.summary().get("added"));
        assertEquals(1, diff.summary().get("updated"));
        assertEquals(1, diff.summary().get("removed"));
        assertEquals(3, diff.summary().get("nodeCount"));
        assertEquals(3, diff.summary().get("existingNodeCount"));
        assertEquals("replace", diff.summary().get("mode"));
        assertEquals(List.of("added", "updated", "removed", "summary"),
                new java.util.ArrayList<>(diff.toPayload().keySet()));
    }

    @Test
    void blankOrInvalidExistingContentTreatedAsEmptyBaseline() {
        List<AiGeneratedNode> generated = List.of(
                new AiGeneratedNode("n1", "text", null, "标题", 0, 0, 100, 30, 0, Map.of(), Map.of("text", "x")));

        GenerationDiff blank = GenerationDiffCalculator.diff(generated, null);
        GenerationDiff invalid = GenerationDiffCalculator.diff(generated, "not-json");

        assertEquals(List.of("n1"), blank.added());
        assertTrue(blank.removed().isEmpty());
        assertEquals(List.of("n1"), invalid.added());
        assertEquals(0, invalid.summary().get("existingNodeCount"));
    }
}
