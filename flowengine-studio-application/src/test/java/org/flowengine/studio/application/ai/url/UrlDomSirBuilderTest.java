package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-22 WP2：DOM 为主构建 SIR（Catalog 可映射校验、交互元素占位事件、样式/图表/图标/标记透传、
 * iframe/shadow DOM/隐藏文本/重复文本/canvas/pseudo 文本标记与 unmapped 显式记录、URL 脱敏）。
 */
@Tag("local")
class UrlDomSirBuilderTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final SirCatalogMapper mapper = new SirCatalogMapper();
    private final UrlDomSirBuilder builder = new UrlDomSirBuilder(mapper);

    @Test
    void buildsSirFromDomAsPrimarySource() {
        UrlCaptureResult capture = UrlTestSupport.sampleCapture(false);

        UrlDomSirBuilder.BuildOutcome outcome = builder.build(capture, 1440, 900);
        SirDocument sir = outcome.sir();

        assertEquals(UrlConstants.SIR_VERSION, sir.getSirVersion());
        assertEquals("URL", sir.getSource().getType());
        assertEquals("HTML", sir.getSource().getFormat());
        assertEquals("https://example.com/fixture", sir.getSource().getAssetId());
        assertEquals(1440, sir.getSource().getViewport().getWidth());
        assertEquals(900, sir.getSource().getViewport().getHeight());
        assertEquals(64, sir.getSource().getSha256().length());
        assertEquals("Example Fixture", sir.getPage().getTitle());
        assertNotNull(sir.getPage().getArchetype());

        assertEquals(List.of("#1677ff", "#1f2937"), sir.getTokens().getColors());
        assertEquals("Inter", sir.getTokens().getFontFamily());
        assertEquals(List.of(14, 20), sir.getTokens().getFontSizes());
        assertEquals(6, sir.getTokens().getRadius());

        // 8 个可映射元素（root/header/heading/button/table/chart/input/link），mystery-widget 不入 SIR
        assertEquals(8, outcome.elementCount());
        assertEquals(1, outcome.skippedUnmappable());
        assertEquals(8, sir.childCount());
        assertTrue(sir.getSections().size() >= 3, "应按 sectionHint 分组为 page/header/main 等区块");

        // 交互元素：button/input/link = 3，全部映射为可映射 Catalog 节点并带占位事件
        assertEquals(3, outcome.interactiveElements());
        assertEquals(3, outcome.interactiveMapped());
        assertEquals(1.0d, (Double) outcome.summary().get("interactiveMappingCoverage"), 0.0001d);
        assertEquals(3, outcome.summary().get("interactiveElements"));
        assertEquals(3, outcome.summary().get("interactiveMapped"));

        List<SirDocument.Child> children = sir.allChildren();
        SirDocument.Child button = child(children, "el-button");
        assertEquals("button", button.getCatalogType());
        assertEquals("查询", button.getText());
        assertEquals("search", button.getIcon());
        assertEquals(Boolean.TRUE, button.getInteractive());
        assertEquals(UrlConstants.INTERACTIVE_PLACEHOLDER_EVENT, button.getProps().get("placeholderEvent"));
        assertEquals("dom", button.getTextSource());
        assertEquals("#ffffff", button.getStyle().get("color"));
        assertEquals("#1677ff", button.getStyle().get("fill"));
        assertEquals(0.95d, button.getConfidence(), 0.0001d);
        assertEquals(4, button.getBbox().length);
        assertEquals(1200d, button.getBbox()[0], 0.01d);
        assertEquals(70d, button.getBbox()[1], 0.01d);

        SirDocument.Child heading = child(children, "el-heading");
        assertEquals("heading", heading.getCatalogType(), "SIR 保留原始类型名，交给共享 Catalog 映射归一");
        assertFalse(heading.getProps().containsKey("placeholderEvent"));
        assertEquals("#1f2937", heading.getStyle().get("color"));
        assertEquals(20d, ((Number) heading.getStyle().get("fontSize")).doubleValue(), 0.001d);
        assertEquals(700, ((Number) heading.getStyle().get("fontWeight")).intValue());

        SirDocument.Child chart = child(children, "el-chart");
        assertEquals("chart-line", chart.getCatalogType());
        assertNotNull(chart.getChart());
        assertEquals("line", chart.getChart().getType());
        assertEquals("月度趋势", chart.getChart().getTitle());
        assertEquals(List.of("销售额"), chart.getChart().getSeries());
        assertEquals(List.of("1月", "2月", "3月"), chart.getChart().getCategories());

        // unmapped：无法映射的元素 + 抓取阶段未解析项（iframe）显式保留
        assertEquals(2, outcome.unmappedCount());
        assertTrue(sir.getUnmapped().stream().anyMatch(u -> "el-mystery".equals(u.getElementId())
                && "UNKNOWN_OR_NON_GENERATABLE_TYPE".equals(u.getReason())));
        assertTrue(sir.getUnmapped().stream().anyMatch(u -> "iframe-1".equals(u.getElementId())
                && "IFRAME_NOT_PARSED".equals(u.getReason())));

        // SIR.perception：模式/来源/外部资源策略/标记/布局树/无障碍树/资源摘要
        Map<String, Object> perception = sir.getPerception();
        assertEquals(UrlConstants.MODE_DOM_ONLY, perception.get("mode"));
        assertEquals(Boolean.TRUE, perception.get("domPrimary"));
        assertEquals("URL", perception.get("source"));
        assertEquals(UrlConstants.EXTERNAL_ASSET_PLACEHOLDER, perception.get("externalAssetPolicy"));
        assertEquals(3, perception.get("interactiveElements"));
        assertEquals(3, perception.get("interactiveMapped"));
        assertEquals(1, perception.get("layoutTreeSize"));
        assertEquals(12, perception.get("accessibilityNodeCount"));
        assertEquals("dom", perception.get("textSource"));
        @SuppressWarnings("unchecked")
        Map<String, Object> markers = (Map<String, Object>) perception.get("markers");
        assertNotNull(markers);
        assertTrue(markers.containsKey("iframes"));
        assertTrue(markers.containsKey("shadowDom"));
        assertTrue(markers.containsKey("hiddenTexts"));
        assertTrue(markers.containsKey("duplicateTexts"));
        assertTrue(markers.containsKey("pseudoTexts"));
        assertTrue(perception.containsKey("flaggedElements"));
        assertTrue(perception.toString().contains("sticky"));
        assertTrue(perception.toString().contains("https://example.com/assets/app.css"));

        // 共享 Catalog 映射：SIR 全部元素可映射（sirMappingCoverage=1.0），产出 UI 节点
        SirCatalogMapper.MappingOutcome mapping = mapper.map(sir, 1440, 900);
        assertEquals(8, mapping.totalElements());
        assertEquals(8, mapping.mappedElements());
        assertEquals(1.0d, mapping.mappingCoverage(), 0.0001d);
        assertTrue(mapping.typeCounts().containsKey("frame"));
        assertTrue(mapping.typeCounts().containsKey("text"));
        assertTrue(mapping.typeCounts().containsKey("button"));
        assertTrue(mapping.typeCounts().containsKey("table"));
        assertTrue(mapping.typeCounts().containsKey("chart"));
        assertTrue(mapping.typeCounts().containsKey("input"));
        assertTrue(mapping.unmapped().isEmpty());
    }

    @Test
    void topLevelMarkersAreNotLostWhenDomMarkersMissing() {
        UrlCaptureResult base = UrlTestSupport.sampleCapture(false);
        ObjectNode dom = base.dom().deepCopy();
        dom.remove("markers");
        dom.remove("unmapped");
        UrlCaptureResult capture = new UrlCaptureResult(
                base.requestedUrl(), base.finalUrl(), base.httpStatus(), base.contentType(), base.title(),
                base.robots(), base.redirectChain(), base.redirectCount(), base.loadTimedOut(),
                base.screenshots(), base.screenshotMeta(), dom, base.resources(), base.accessibility(),
                base.layoutTree(), base.markers(), base.unmapped(), base.metrics(), base.warnings(),
                base.engine(), base.durationMs());

        UrlDomSirBuilder.BuildOutcome outcome = builder.build(capture, 1440, 900);

        assertEquals(8, outcome.elementCount());
        @SuppressWarnings("unchecked")
        Map<String, Object> markers = (Map<String, Object>) outcome.sir().getPerception().get("markers");
        assertNotNull(markers);
        assertTrue(markers.containsKey("iframes"), "DOM 中缺少 markers 时应回退到抓取结果的 markers");
        assertEquals(1, outcome.unmappedCount(), "DOM 中缺少 unmapped 时应回退到抓取结果的 unmapped");
    }

    @Test
    void unmatchedAndOversizedValuesAreSanitizedAndClamped() {
        ObjectNode dom = MAPPER.createObjectNode();
        dom.put("title", "x".repeat(300));
        ObjectNode markers = dom.putObject("markers");
        markers.putArray("pseudoTexts").addObject();
        ObjectNode token = dom.putObject("tokens");
        token.put("fontFamily", "  Inter, sans-serif  ");
        token.putArray("colors").add("rgb(1,2,3)").add("javascript:alert(1)").add("<script>");
        token.putArray("fontSizes").add(14).add(999);
        token.put("radius", 8);
        com.fasterxml.jackson.databind.node.ArrayNode elements = dom.putArray("elements");
        ObjectNode el = elements.addObject();
        el.put("id", "el-1");
        el.put("catalogType", "text");
        el.put("text", "<b>加粗</b> " + "文本".repeat(800));
        el.putArray("rect").add(-50).add(40).add(5000).add(40);
        el.put("sectionHint", "main");
        el.put("interactive", false);
        ObjectNode style = el.putObject("style");
        style.put("color", "expression(alert(1))");
        style.put("fill", "url(javascript:alert(1))");
        style.put("fontSize", 400);
        style.put("fontWeight", 50);
        style.put("textAlign", "center");
        dom.putObject("markers").putArray("pseudoTexts");

        UrlCaptureResult capture = new UrlCaptureResult(
                "https://example.com/sanitize", "https://example.com/sanitize?token=secret#frag", 200,
                "text/html", null, null, List.of(), 0, false, Map.of(), Map.of(), dom, List.of(),
                null, List.of(), markers, List.of(), Map.of(), List.of(), "engine", 10L);

        UrlDomSirBuilder.BuildOutcome outcome = builder.build(capture, 1440, 900);
        SirDocument sir = outcome.sir();

        assertEquals("https://example.com/sanitize", sir.getSource().getAssetId(), "assetId 必须脱敏（丢弃查询串/片段）");
        assertEquals(200, sir.getPage().getTitle().length());
        SirDocument.Child el1 = sir.allChildren().get(0);
        // bbox 被 clamp 到视口与合理高度内
        assertEquals(0d, el1.getBbox()[0], 0.01d);
        assertEquals(1440d, el1.getBbox()[2], 0.01d);
        assertEquals(40d, el1.getBbox()[3], 0.01d, "height 参数为视口高度 900 但 clamp 上限 1200，保持原 40");
        // 非法样式被过滤，合法样式保留
        assertFalse(el1.getStyle().containsKey("color"));
        assertFalse(el1.getStyle().containsKey("fill"));
        assertFalse(el1.getStyle().containsKey("fontSize"));
        assertFalse(el1.getStyle().containsKey("fontWeight"));
        assertEquals("center", el1.getStyle().get("textAlign"));
        // 文本超长被截断
        assertTrue(el1.getText().length() <= 1200);
        // tokens 仅保留合法颜色/字号
        assertEquals(1, sir.getTokens().getColors().size());
        assertEquals("rgb(1,2,3)", sir.getTokens().getColors().get(0));
        assertEquals(List.of(14), sir.getTokens().getFontSizes());
    }

    @Test
    void emptyDomThrowsSirInvalid() {
        ObjectNode dom = MAPPER.createObjectNode();
        dom.putArray("elements");
        UrlCaptureResult capture = new UrlCaptureResult(
                "https://example.com/empty", "https://example.com/empty", 200, "text/html", "", null,
                List.of(), 0, false, Map.of(), Map.of(), dom, List.of(), null, List.of(),
                MAPPER.createObjectNode(), List.of(), Map.of(), List.of(), "engine", 5L);

        UrlException error = assertThrows(UrlException.class, () -> builder.build(capture, 1440, 900));
        assertEquals(UrlConstants.ERR_SIR_INVALID, error.code());
    }

    @Test
    void allUnmappableElementsThrowSirInvalid() {
        ObjectNode dom = MAPPER.createObjectNode();
        dom.put("title", "Only Unknown");
        com.fasterxml.jackson.databind.node.ArrayNode elements = dom.putArray("elements");
        ObjectNode el = elements.addObject();
        el.put("id", "el-x");
        el.put("catalogType", "totally-unknown-widget");
        el.putArray("rect").add(0).add(0).add(100).add(40);
        el.put("sectionHint", "main");
        UrlCaptureResult capture = new UrlCaptureResult(
                "https://example.com/unknown", "https://example.com/unknown", 200, "text/html", "Only Unknown",
                null, List.of(), 0, false, Map.of(), Map.of(), dom, List.of(), null, List.of(),
                MAPPER.createObjectNode(), List.of(), Map.of(), List.of(), "engine", 5L);

        UrlException error = assertThrows(UrlException.class, () -> builder.build(capture, 1440, 900));
        assertEquals(UrlConstants.ERR_SIR_INVALID, error.code());
    }

    @Test
    void nullCaptureRejected() {
        UrlException error = assertThrows(UrlException.class, () -> builder.build(null, 1440, 900));
        assertEquals(UrlConstants.ERR_CAPTURE_FAILED, error.code());
    }

    @Test
    void interactivePlaceholderEventNeverContainsScript() {
        UrlCaptureResult capture = UrlTestSupport.sampleCapture(false);
        UrlDomSirBuilder.BuildOutcome outcome = builder.build(capture, 1440, 900);
        for (SirDocument.Child child : outcome.sir().allChildren()) {
            Object placeholder = child.getProps() == null ? null : child.getProps().get("placeholderEvent");
            if (placeholder != null) {
                assertEquals(UrlConstants.INTERACTIVE_PLACEHOLDER_EVENT, placeholder);
                assertFalse(String.valueOf(placeholder).contains("<"));
                assertFalse(String.valueOf(placeholder).contains("script"));
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>(outcome.summary());
        assertEquals(8, summary.get("elementCount"));
        assertEquals(3, summary.get("sectionCount"));
    }

    private static SirDocument.Child child(List<SirDocument.Child> children, String id) {
        return children.stream().filter(c -> id.equals(c.getId())).findFirst()
                .orElseThrow(() -> new AssertionError("缺少子项: " + id));
    }
}
