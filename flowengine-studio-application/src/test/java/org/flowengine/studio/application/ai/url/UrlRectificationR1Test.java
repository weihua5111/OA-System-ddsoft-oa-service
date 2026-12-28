package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.validation.RepairProposalPort;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua STOP-STUDIO-AI-22 R1 回归：
 * <ul>
 *   <li>URL 期望组件/区块词表对齐（sidebar/toc、sidebar/nav、code-block、biz-calendar/calendar、
 *       chart(canvas)/chart(canvas/svg) 渲染载体限定按泛 chart 命中；真实图表类型限定口径不变）；</li>
 *   <li>AI-11 修复轮不得把大页面候选塌缩为极少节点后当作成功产物。</li>
 * </ul>
 */
@Tag("local")
class UrlRectificationR1Test {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void sirCatalogMapperAlignsUrlExpectedVocabulary() {
        SirCatalogMapper mapper = new SirCatalogMapper();

        assertEquals("menu", mapper.canonicalType("sidebar/toc"));
        assertEquals("menu", mapper.canonicalType("sidebar/nav"));
        assertEquals("codeBlock", mapper.canonicalType("code-block"));
        assertEquals("biz-calendar", mapper.canonicalType("biz-calendar/calendar"));
        // 既有别名不受影响
        assertEquals("menu", mapper.canonicalType("sidebar"));
        assertEquals("biz-calendar", mapper.canonicalType("calendar"));
        assertEquals("pageHeader", mapper.canonicalType("header"));
        assertEquals("chart", mapper.canonicalType("chart(canvas)"));

        assertTrue(SirCatalogMapper.isKnownChartType("line"));
        assertTrue(SirCatalogMapper.isKnownChartType("折线图"));
        assertTrue(SirCatalogMapper.isKnownChartType("chart(bar)"));
        assertFalse(SirCatalogMapper.isKnownChartType("canvas"));
        assertFalse(SirCatalogMapper.isKnownChartType("canvas/svg"));
        assertFalse(SirCatalogMapper.isKnownChartType(""));
        assertFalse(SirCatalogMapper.isKnownChartType(null));
    }

    @Test
    void fidelityEvaluatorTreatsRenderCarrierChartQualifierAsGenericChart() {
        List<AiGeneratedNode> nodes = List.of(
                new AiGeneratedNode("n1", "frame", null, "page-shell", 0, 0, 1440, 900, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n2", "pageHeader", "n1", "header", 0, 0, 1440, 60, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n3", "menu", "n1", "nav", 0, 60, 260, 840, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n4", "chart", "n1", "图表", 300, 460, 600, 200, 0,
                        Map.of(), Map.of("chartType", "line", "title", "Line")),
                new AiGeneratedNode("n5", "card", "n1", "card", 300, 120, 600, 200, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n6", "codeBlock", "n1", "code", 300, 680, 600, 120, 0,
                        Map.of(), Map.of("text", "const a = 1;")),
                new AiGeneratedNode("n7", "biz-calendar", "n1", "calendar", 300, 820, 600, 160, 0,
                        Map.of(), Map.of()));
        SirCatalogMapper.MappingOutcome mapping = new SirCatalogMapper.MappingOutcome(
                nodes, nodes.size(), nodes.size(), List.of(), Map.of(), 1.0d, 0);

        VisionFidelityEvaluator evaluator = new VisionFidelityEvaluator();
        VisionFidelityEvaluator.ExpectedSpec expected = new VisionFidelityEvaluator.ExpectedSpec(
                "url-echarts-examples", "url",
                List.of("page-shell", "header", "sidebar/nav", "card", "chart(canvas)", "code-block",
                        "biz-calendar/calendar"),
                List.of(), List.of());
        VisionFidelityEvaluator.FidelityReport report = evaluator.evaluate(
                expected, null, new SirCatalogMapper(), mapping, null, 0, true, "threshold-reached",
                "playwright", true);

        assertEquals(1.0, report.componentMappingCoverage(), 0.0001,
                "缺失: " + report.missingExpectedComponents());
        assertEquals(7, report.expectedComponentCount());
        assertEquals(7, report.expectedComponentMatched());
        // 区块序列：chart(canvas) 归一为泛 "chart"，匹配实际 chart(line)；biz-calendar/calendar 归一 widget:biz-calendar
        assertEquals(List.of("page-shell", "header", "card", "chart", "widget:biz-calendar"),
                report.details().get("expectedBlockSequence"));
        assertEquals(List.of("page-shell", "header", "card", "chart(line)", "widget:biz-calendar"),
                report.details().get("actualBlockSequence"));
        assertEquals(1.0, report.blockStructureConsistency(), 0.0001);

        // 真实图表类型限定仍要求精确命中（AI-21 口径不变）：期望 chart(pie) 但实际 line → 不命中
        VisionFidelityEvaluator.ExpectedSpec mismatch = new VisionFidelityEvaluator.ExpectedSpec(
                "chart-mismatch", "url", List.of("chart(pie)"), List.of(), List.of());
        VisionFidelityEvaluator.FidelityReport mismatchReport = evaluator.evaluate(
                mismatch, null, new SirCatalogMapper(), mapping, null, 0, true, "threshold-reached",
                "playwright", true);
        assertEquals(0.0, mismatchReport.componentMappingCoverage(), 0.0001);
        assertTrue(mismatchReport.missingExpectedComponents().contains("chart(pie)"));

        // chart(canvas/svg) 同样按泛 chart 命中
        VisionFidelityEvaluator.ExpectedSpec carrierSvg = new VisionFidelityEvaluator.ExpectedSpec(
                "chart-carrier-svg", "url", List.of("chart(canvas/svg)"), List.of(), List.of());
        VisionFidelityEvaluator.FidelityReport carrierReport = evaluator.evaluate(
                carrierSvg, null, new SirCatalogMapper(), mapping, null, 0, true, "threshold-reached",
                "playwright", true);
        assertEquals(1.0, carrierReport.componentMappingCoverage(), 0.0001);
    }

    @Test
    void documentCompilerRejectsCollapsedRepairProposal() {
        List<AiGeneratedNode> candidate = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String text = i == 0 ? "<script>alert(1)</script>" : "安全文本" + i;
            candidate.add(new AiGeneratedNode("v-" + i, "text", null, "文本", 40, 40 + i * 48, 240, 40, 0,
                    Map.of("color", "#1f2937"), Map.of("text", text)));
        }
        // VLM 返回 1 个合法节点（模拟把大页面塌缩成 <hr>/单节点）
        ObjectNode root = MAPPER.createObjectNode();
        ArrayNode nodes = root.putArray("nodes");
        ObjectNode node = nodes.addObject();
        node.put("id", "v-0");
        node.put("type", "divider");
        node.putNull("parentId");
        node.put("name", "hr");
        node.put("left", 0);
        node.put("top", 0);
        node.put("width", 1440);
        node.put("height", 4);
        node.put("rotate", 0);
        node.putObject("style");
        node.putObject("props");
        RepairProposalPort collapsePort = feedback -> root;

        VisionDocumentCompiler compiler =
                new VisionDocumentCompiler(new StrictGenerationValidatorAdapter());
        VisionDocumentCompiler.CompileOutcome outcome = compiler.compile(candidate, collapsePort);

        assertFalse(outcome.ok(), "塌缩的修复提案不得被当作成功产物");
        assertEquals("REPAIR_COLLAPSED", outcome.failureCode());
        assertTrue(outcome.errors().stream().anyMatch(e -> e.contains("塌缩")),
                "错误应明确说明节点数塌缩: " + outcome.errors());
        assertTrue(outcome.nodes().size() >= 2 || outcome.nodes().isEmpty(),
                "失败时不得返回塌缩后的单节点作为成功产物");
    }
}
