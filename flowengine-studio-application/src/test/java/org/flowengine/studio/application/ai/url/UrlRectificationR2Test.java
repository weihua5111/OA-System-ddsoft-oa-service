package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewHtmlBuilder;
import org.flowengine.studio.application.ai.vision.render.VisionViewport;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua STOP-STUDIO-AI-22 R2 回归：
 * <ul>
 *   <li>页面真实底色透传到根容器；DOM 抓取菜单/页头/表格/代码块/面包屑映射去原型占位；</li>
 *   <li>图表数值写入 props.series[0].data；DOM image-hint 图表不写 chartType（仍命中 chart(canvas) 组件且
 *       不污染 chartRecognition 口径）；</li>
 *   <li>VLM 非法 JSON（疑似 JSON）重试一次；已由 DOM emit 的图表图不再作为 VLM 候选；</li>
 *   <li>预览渲染：DOM 按钮/菜单/表格不再画原型占位与默认中文项。</li>
 * </ul>
 */
@Tag("local")
class UrlRectificationR2Test {

    private static final SirCatalogMapper MAPPER_INSTANCE = new SirCatalogMapper();

    private static SirDocument.Child child(String id, String type, String text, double[] bbox,
                                           Map<String, Object> props, Map<String, Object> style) {
        return new SirDocument.Child()
                .setId(id)
                .setCatalogType(type)
                .setText(text)
                .setBbox(bbox)
                .setProps(props == null ? new LinkedHashMap<>() : new LinkedHashMap<>(props))
                .setStyle(style == null ? new LinkedHashMap<>() : new LinkedHashMap<>(style))
                .setConfidence(0.95d);
    }

    @Test
    void mapperUsesCapturedBackgroundAndRemovesPrototypePlaceholders() {
        SirDocument sir = new SirDocument();
        sir.getTokens().setBackgroundColor("#ffffff");
        List<SirDocument.Child> children = new ArrayList<>();
        children.add(child("el-header", "header", null, new double[]{0, 0, 1440, 56},
                Map.of("domCapture", true), Map.of("fill", "#ffffff")));
        children.add(child("el-menu", "menu", "导航", new double[]{0, 56, 260, 844},
                Map.of("domCapture", true), Map.of("fill", "#ffffff", "lineHeight", 24)));
        children.add(child("el-chart-img", "chart", null, new double[]{300, 80, 300, 200},
                Map.of("domCapture", true),
                Map.of("fill", "#ffffff")).setChart(new SirDocument.Chart().setSource("image-hint")));
        children.add(child("el-chart-data", "chart-line", "趋势", new double[]{640, 80, 600, 240},
                Map.of("domCapture", true), Map.of("fill", "#ffffff"))
                .setChart(new SirDocument.Chart().setType("line").setTitle("趋势")
                        .setSeries(List.of("销售额")).setCategories(List.of("A", "B"))
                        .setSource("chartjs-instance").setValues(List.of(3.5d, 7.0d))));
        children.add(child("el-code", "codeBlock", "const a = 1;", new double[]{300, 340, 600, 120},
                Map.of("domCapture", true), Map.of("fill", "#11171d")));
        children.add(child("el-table", "table", "产品 | 价格", new double[]{300, 480, 600, 200},
                Map.of("domCapture", true), Map.of("fill", "#ffffff")));
        children.add(child("el-crumb", "breadcrumb", "Home / Docs", new double[]{300, 24, 300, 24},
                Map.of("domCapture", true), Map.of()));
        SirDocument.Section section = new SirDocument.Section()
                .setId("sec-1")
                .setRole("main")
                .setLayout(new SirDocument.Layout().setType("column"))
                .setBbox(new double[]{0, 0, 1440, 900})
                .setChildren(children);
        sir.setSections(new ArrayList<>(List.of(section)));

        SirCatalogMapper.MappingOutcome outcome = MAPPER_INSTANCE.map(sir, 1440, 900);
        List<AiGeneratedNode> nodes = outcome.nodes();

        AiGeneratedNode root = nodes.stream().filter(n -> "frame".equals(n.type())).findFirst().orElseThrow();
        Object rootFill = root.style().get("fill");
        assertTrue(rootFill instanceof Map<?, ?> fillMap && "#ffffff".equals(fillMap.get("color")),
                "根容器应使用抓取到的页面真实底色 #ffffff，实际 " + rootFill);

        AiGeneratedNode header = nodes.stream().filter(n -> "pageHeader".equals(n.type())).findFirst().orElseThrow();
        assertFalse(header.props().containsKey("title"), "DOM 页头无真实标题时不得写占位“页面标题”");

        AiGeneratedNode menu = nodes.stream().filter(n -> "menu".equals(n.type())).findFirst().orElseThrow();
        assertEquals(List.of(), menu.props().get("items"), "DOM 菜单不得输出原型默认中文项");
        assertEquals(24, ((Number) menu.style().get("lineHeight")).intValue(), "行高应透传");
        assertEquals(Boolean.TRUE, menu.style().get("domCapture"));

        AiGeneratedNode imageHint = nodes.stream().filter(n -> "chart".equals(n.type())
                && n.left() == 300d).findFirst().orElseThrow();
        assertFalse(imageHint.props().containsKey("chartType"), "image-hint 图表不得写 chartType");
        assertFalse(imageHint.props().containsKey("title"), "无真实标题的图表不得写占位“图表”");

        AiGeneratedNode dataChart = nodes.stream().filter(n -> "chart".equals(n.type())
                && "line".equals(n.props().get("chartType"))).findFirst().orElseThrow();
        assertEquals("line", dataChart.props().get("chartType"));
        Object series = dataChart.props().get("series");
        assertTrue(series instanceof List<?> list && !list.isEmpty(), "真实数值应写入 props.series");
        Object first = ((List<?>) series).get(0);
        assertTrue(first instanceof Map<?, ?> map && map.get("data") instanceof List<?> data
                && data.size() == 2 && ((Number) data.get(1)).doubleValue() == 7.0d,
                "series[0].data 应为真实数值数组，实际 " + series);

        AiGeneratedNode code = nodes.stream().filter(n -> "codeBlock".equals(n.type())).findFirst().orElseThrow();
        assertEquals("const a = 1;", code.props().get("code"));
        assertEquals(Boolean.FALSE, code.props().get("showHeader"));

        AiGeneratedNode crumb = nodes.stream().filter(n -> "breadcrumb".equals(n.type())).findFirst().orElseThrow();
        assertEquals(List.of("Home / Docs"), crumb.props().get("items"));
    }

    @Test
    void rootBackgroundFallsBackToDefaultWhenTokensMissing() {
        SirDocument sir = new SirDocument();
        sir.getTokens().setBackgroundColor(null);
        SirDocument.Child text = child("el-text", "text", "hello", new double[]{10, 10, 200, 24},
                Map.of("domCapture", true), Map.of("color", "#111111"));
        sir.setSections(new ArrayList<>(List.of(new SirDocument.Section()
                .setId("sec-1").setRole("main")
                .setLayout(new SirDocument.Layout().setType("column"))
                .setBbox(new double[]{0, 0, 1440, 900})
                .setChildren(new ArrayList<>(List.of(text))))));
        AiGeneratedNode root = MAPPER_INSTANCE.map(sir, 1440, 900).nodes().stream()
                .filter(n -> "frame".equals(n.type())).findFirst().orElseThrow();
        Object fill = root.style().get("fill");
        assertTrue(fill instanceof Map<?, ?> map && "#f5f7fa".equals(map.get("color")),
                "未抓取到底色时保持 #f5f7fa 默认值");
    }

    @Test
    void chartWithoutChartTypeKeepsGenericChartComponentAndChartRecognition() {
        List<AiGeneratedNode> nodes = List.of(
                new AiGeneratedNode("n1", "frame", null, "page-shell", 0, 0, 1440, 900, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n2", "pageHeader", "n1", "header", 0, 0, 1440, 60, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n3", "card", "n1", "card", 200, 80, 600, 200, 0,
                        Map.of(), Map.of()),
                new AiGeneratedNode("n4", "chart", "n1", "chart", 200, 320, 600, 240, 0,
                        Map.of(), Map.of()));
        SirCatalogMapper.MappingOutcome mapping = new SirCatalogMapper.MappingOutcome(
                nodes, nodes.size(), nodes.size(), List.of(), Map.of(), 1.0d, 0);
        VisionFidelityEvaluator evaluator = new VisionFidelityEvaluator();
        VisionFidelityEvaluator.ExpectedSpec expected = new VisionFidelityEvaluator.ExpectedSpec(
                "url-echarts-examples", "url",
                List.of("page-shell", "header", "card", "chart(canvas)"), List.of(), List.of());
        VisionFidelityEvaluator.FidelityReport report = evaluator.evaluate(expected, null,
                new SirCatalogMapper(), mapping, null, 0, true, "threshold-reached", "playwright", true);

        assertEquals(1.0, report.componentMappingCoverage(), 0.0001,
                "缺失: " + report.missingExpectedComponents());
        assertEquals(1.0, report.chartRecognition(), 0.0001,
                "空期望图表类型 + DOM 图表不写 chartType 时 chartRecognition 应保持 1.0");
        assertEquals(List.of("page-shell", "header", "card", "chart"),
                report.details().get("expectedBlockSequence"));
        assertEquals(List.of("page-shell", "header", "card", "chart(line)"),
                report.details().get("actualBlockSequence"));
        assertEquals(1.0, report.blockStructureConsistency(), 0.0001);
    }

    @Test
    void vlmInvalidJsonRetriesOnceWithStrictPromptAndAccumulatesUsage() {
        UrlCaptureResult capture = UrlTestSupport.sampleCapture(true);
        UrlDomSirBuilder builder = new UrlDomSirBuilder(MAPPER_INSTANCE);
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        String successJson = "{\"charts\":[{\"id\":\"canvas-1\",\"type\":\"bar\",\"title\":\"销量图\","
                + "\"series\":[\"销量\"],\"categories\":[\"A\",\"B\"]}],"
                + "\"archetype\":\"dashboard\",\"semantics\":{},\"notes\":\"重试后成功\"}";
        String brokenJson = "{ \"charts\": [ 这不是合法 JSON";
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort()
                .enqueueText(brokenJson)
                .enqueueText(successJson);
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, UrlTestSupport.defaultSettings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-r2-1");

        assertTrue(outcome.used(), "疑似 JSON 非法输出应重试一次并成功");
        assertFalse(outcome.degraded());
        assertEquals(UrlConstants.MODE_DOM_PLUS_VLM, outcome.mode());
        assertEquals(2, outcome.vlmCalls(), "重试一次后累计调用次数应为 2");
        assertEquals(240, outcome.promptTokens());
        assertEquals(160, outcome.completionTokens());
        assertEquals(1, outcome.chartsAdded());
        assertEquals(2, vlm.requests.size());
        assertTrue(vlm.requests.get(1).prompt().contains("上一次输出不是合法 JSON"),
                "重试请求应追加更严格的 JSON 输出约束");

        // 两次均非法 → 仍如实降级 DOM_ONLY
        UrlTestSupport.FakeVlmPort bad = new UrlTestSupport.FakeVlmPort()
                .enqueueText("{ bad json one")
                .enqueueText("{ bad json two");
        SirDocument sir2 = builder.build(capture, 1440, 900).sir();
        UrlVlmEnricher.EnrichOutcome degraded = new UrlVlmEnricher(bad, UrlTestSupport.defaultSettings())
                .enrich(sir2, capture, capture.primaryScreenshot(), "run-r2-2");
        assertFalse(degraded.used());
        assertTrue(degraded.degraded());
        assertEquals(UrlConstants.MODE_DOM_ONLY, degraded.mode());
        assertEquals("VLM_OUTPUT_INVALID", degraded.errorCode());
        assertEquals(2, bad.requests.size(), "只重试一次");
    }

    @Test
    void vlmSkipsChartImagesAlreadyEmittedAsChartNodes() {
        UrlCaptureResult base = UrlTestSupport.sampleCapture(false);
        ObjectNode dom = ((ObjectNode) base.dom()).deepCopy();
        ObjectNode markers = (ObjectNode) dom.get("markers");
        ArrayNode chartImages = markers.putArray("chartImages");
        ObjectNode entry = chartImages.addObject();
        entry.put("id", "chartimg-1");
        ArrayNode rect = entry.putArray("rect");
        rect.add(200).add(150).add(280).add(200);
        entry.put("text", "Basic Line Chart");
        entry.put("cls", "chart-area");
        entry.put("emittedAsChart", true);
        UrlCaptureResult capture = new UrlCaptureResult(base.requestedUrl(), base.finalUrl(), base.httpStatus(),
                base.contentType(), base.title(), base.robots(), base.redirectChain(), base.redirectCount(),
                base.loadTimedOut(), base.screenshots(), base.screenshotMeta(), dom, base.resources(),
                base.accessibility(), base.layoutTree(), dom.path("markers"), base.unmapped(), base.metrics(),
                base.warnings(), base.engine(), base.durationMs());
        SirDocument sir = new UrlDomSirBuilder(MAPPER_INSTANCE).build(capture, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort()
                .enqueueText("{\"charts\":[],\"archetype\":\"detail\",\"semantics\":{},\"notes\":\"ok\"}");
        UrlVlmEnricher.EnrichOutcome outcome = new UrlVlmEnricher(vlm, UrlTestSupport.defaultSettings())
                .enrich(sir, capture, capture.primaryScreenshot(), "run-r2-3");
        assertTrue(outcome.used());
        assertEquals(0, outcome.chartsAdded());
        assertFalse(vlm.requests.get(0).prompt().contains("chartimg-1"),
                "已由 DOM emit 的图表图不应再作为 VLM 候选");
    }

    @Test
    void previewRendererUsesCapturedStylesWithoutPrototypePlaceholders() {
        Map<String, Object> rootStyle = new LinkedHashMap<>();
        rootStyle.put("fill", Map.of("type", "solid", "color", "#ffffff", "opacity", 1d));
        Map<String, Object> domMenuStyle = new LinkedHashMap<>();
        domMenuStyle.put("fill", Map.of("type", "solid", "color", "#ffffff", "opacity", 1d));
        domMenuStyle.put("domCapture", true);
        Map<String, Object> domButtonStyle = new LinkedHashMap<>();
        domButtonStyle.put("color", "rgb(0, 107, 214)");
        domButtonStyle.put("fontSize", 13);
        domButtonStyle.put("domCapture", true);
        Map<String, Object> domTableStyle = new LinkedHashMap<>();
        domTableStyle.put("fill", Map.of("type", "solid", "color", "#ffffff", "opacity", 1d));
        domTableStyle.put("domCapture", true);
        List<AiGeneratedNode> nodes = List.of(
                new AiGeneratedNode("n1", "frame", null, "page-shell", 0, 0, 1440, 900, 0, rootStyle, Map.of()),
                new AiGeneratedNode("n2", "menu", "n1", "nav", 0, 0, 260, 900, 0, domMenuStyle,
                        Map.of("items", List.of())),
                new AiGeneratedNode("n3", "table", "n1", "table", 300, 80, 600, 200, 0, domTableStyle, Map.of()),
                new AiGeneratedNode("n4", "button", "n1", "Outline", 300, 320, 120, 32, 0, domButtonStyle,
                        Map.of("text", "Outline")));
        DraftPreviewHtmlBuilder builder = new DraftPreviewHtmlBuilder();
        String html = builder.build(nodes, VisionViewport.desktop());
        assertNotNull(html);
        assertTrue(html.contains("background:#ffffff"), "根容器/卡片应按捕获底色绘制");
        assertFalse(html.contains("工作台"), "DOM 菜单不得渲染原型默认中文项");
        assertFalse(html.contains("数据表格"), "DOM 表格不得渲染占位“数据表格”");
        assertTrue(html.contains("background:transparent"), "DOM 透明底按钮不应被画成实心蓝块");
        assertTrue(html.contains("Outline"));
    }
}
