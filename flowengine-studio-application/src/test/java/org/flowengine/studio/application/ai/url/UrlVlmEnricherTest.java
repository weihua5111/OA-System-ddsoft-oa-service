package org.flowengine.studio.application.ai.url;

import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-22 WP2：VLM 补充语义/未解析图表（经 VISION 能力位，只读复用 VisionVlmPort）与 DOM_ONLY 真实降级：
 * 成功时补充 chart 节点并移除对应 unmapped；端口缺失/禁用/调用异常/截断/非法输出时均真实降级为 DOM_ONLY
 * 并在 SIR.perception 标注 degraded/errorCode，不冒充 VLM。
 */
@Tag("local")
class UrlVlmEnricherTest {

    private final SirCatalogMapper mapper = new SirCatalogMapper();
    private final UrlDomSirBuilder builder = new UrlDomSirBuilder(mapper);

    private static UrlSettings settings() {
        return UrlTestSupport.defaultSettings();
    }

    private static UrlCaptureResult canvasCapture() {
        return UrlTestSupport.sampleCapture(true);
    }

    private static final String SUCCESS_JSON = "{\"charts\":[{\"id\":\"canvas-1\",\"type\":\"bar\","
            + "\"title\":\"销量图\",\"series\":[\"销量\"],\"categories\":[\"A\",\"B\"]}],"
            + "\"archetype\":\"dashboard\",\"semantics\":{\"icons\":[\"搜索\"],\"sections\":[\"顶部筛选\"]},"
            + "\"notes\":\"补充完成\"}";

    @Test
    void vlmSupplementAddsChartAndRemovesResolvedUnmapped() {
        UrlCaptureResult capture = canvasCapture();
        UrlDomSirBuilder.BuildOutcome build = builder.build(capture, 1440, 900);
        SirDocument sir = build.sir();
        assertTrue(sir.getUnmapped().stream().anyMatch(u -> "canvas-1".equals(u.getElementId())),
                "前置：canvas-1 应作为未解析图表在 unmapped 中");

        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort().enqueueText(SUCCESS_JSON);
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, settings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-1");

        assertTrue(outcome.used());
        assertFalse(outcome.degraded());
        assertEquals(UrlConstants.MODE_DOM_PLUS_VLM, outcome.mode());
        assertEquals("vision-primary-deepseek-v4.1-flash-1214:deepseek-v4.1-flash-1214", outcome.modelKey());
        assertEquals("vision-primary-deepseek-v4.1-flash-1214", outcome.endpoint());
        assertEquals("deepseek-v4.1-flash-1214", outcome.model());
        assertEquals(120, outcome.promptTokens());
        assertEquals(80, outcome.completionTokens());
        assertEquals(1, outcome.vlmCalls());
        assertEquals(1, outcome.chartsAdded());
        assertEquals("补充完成", outcome.note());
        assertNull(outcome.errorCode());

        // 请求经 VISION 能力位并携带页面截图 data URL（仅用于本次调用，不落摘要）
        assertEquals(1, vlm.requests.size());
        VisionVlmPort.VlmRequest request = vlm.requests.get(0);
        assertEquals("vision", request.capability());
        assertEquals(1, request.imageDataUrls().size());
        assertTrue(request.imageDataUrls().get(0).startsWith("data:image/png;base64,"));
        assertTrue(request.prompt().contains("canvas-1"));
        assertTrue(request.prompt().contains("1440x900"));
        assertEquals("url-vlm-run-1", request.correlationId());

        // SIR 新增 chart 子项，原 unmapped(canvas-1) 被移除，archetype 被补充
        boolean hasVlmChart = sir.allChildren().stream().anyMatch(c -> "vlm-canvas-1".equals(c.getId())
                && "chart".equals(c.getCatalogType())
                && c.getChart() != null && "bar".equals(c.getChart().getType())
                && "销量图".equals(c.getChart().getTitle()));
        assertTrue(hasVlmChart, "应新增 VLM 补充的 chart 节点");
        assertTrue(sir.getUnmapped().stream().noneMatch(u -> "canvas-1".equals(u.getElementId())),
                "已解析的 canvas-1 应从 unmapped 移除");
        assertTrue(sir.getUnmapped().stream().anyMatch(u -> "iframe-1".equals(u.getElementId())),
                "未解析的 iframe 仍保留在 unmapped");
        assertEquals("dashboard", sir.getPage().getArchetype());

        @SuppressWarnings("unchecked")
        Map<String, Object> vlmInfo = (Map<String, Object>) sir.getPerception().get("vlm");
        assertNotNull(vlmInfo);
        assertEquals(Boolean.TRUE, vlmInfo.get("used"));
        assertEquals(Boolean.FALSE, vlmInfo.get("degraded"));
        assertEquals(1, vlmInfo.get("candidateCount"));
        assertEquals(1, vlmInfo.get("chartsAdded"));
        assertEquals(1, vlmInfo.get("unmappedRemoved"));
        assertEquals(UrlConstants.MODE_DOM_PLUS_VLM, sir.getPerception().get("mode"));
        assertNotNull(vlmInfo.get("semantics"));

        // 补充后的 SIR 仍能被共享 Catalog 映射（chart-bar 在 SIR 里 catalogType=chart，由 mapper 归一）
        SirCatalogMapper.MappingOutcome mapping = mapper.map(sir, 1440, 900);
        assertTrue(mapping.typeCounts().containsKey("chart"));
    }

    @Test
    void vlmExceptionDegradesToDomOnlyWithHonestMarkers() {
        UrlCaptureResult capture = canvasCapture();
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort()
                .failWith(new RuntimeException("gateway timeout"));
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, settings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-2");

        assertFalse(outcome.used());
        assertTrue(outcome.degraded());
        assertEquals(UrlConstants.MODE_DOM_ONLY, outcome.mode());
        assertNull(outcome.modelKey());
        assertEquals("VLM_UNAVAILABLE", outcome.errorCode());
        assertNotNull(outcome.note());
        assertTrue(outcome.note().contains("DOM_ONLY"));
        // 不冒充 VLM：SIR 中无新增图表，unmapped 保持
        assertTrue(sir.allChildren().stream().noneMatch(c -> "vlm-canvas-1".equals(c.getId())));
        assertTrue(sir.getUnmapped().stream().anyMatch(u -> "canvas-1".equals(u.getElementId())));
        assertEquals(UrlConstants.MODE_DOM_ONLY, sir.getPerception().get("mode"));
        @SuppressWarnings("unchecked")
        Map<String, Object> vlmInfo = (Map<String, Object>) sir.getPerception().get("vlm");
        assertEquals(Boolean.TRUE, vlmInfo.get("degraded"));
        assertEquals("VLM_UNAVAILABLE", vlmInfo.get("errorCode"));
    }

    @Test
    void visionExceptionCodeIsPropagatedIntoDegradedMarker() {
        UrlCaptureResult capture = canvasCapture();
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort()
                .failWith(new CodeException("MODEL_CAPABILITY_UNAVAILABLE"));
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, settings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-3");

        assertTrue(outcome.degraded());
        assertEquals("MODEL_CAPABILITY_UNAVAILABLE", outcome.errorCode());
    }

    @Test
    void invalidJsonOutputDegradesToDomOnly() {
        UrlCaptureResult capture = canvasCapture();
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort().enqueueText("这不是 JSON");
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, settings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-4");

        assertFalse(outcome.used());
        assertTrue(outcome.degraded());
        assertEquals(UrlConstants.MODE_DOM_ONLY, outcome.mode());
        assertEquals("VLM_OUTPUT_INVALID", outcome.errorCode());
        assertTrue(sir.allChildren().stream().noneMatch(c -> c.getCatalogType().equals("chart")
                && "vlm-canvas-1".equals(c.getId())));
    }

    @Test
    void truncatedOutputDegradesToDomOnly() {
        UrlCaptureResult capture = canvasCapture();
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort().enqueue(SUCCESS_JSON, "length");
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, settings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-5");

        assertTrue(outcome.degraded());
        assertEquals("MODEL_TRUNCATED", outcome.errorCode());
        assertEquals(UrlConstants.MODE_DOM_ONLY, outcome.mode());
    }

    @Test
    void emptyOutputDegradesToDomOnly() {
        UrlCaptureResult capture = canvasCapture();
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort().enqueue("   ", "stop");
        UrlVlmEnricher enricher = new UrlVlmEnricher(vlm, settings());

        UrlVlmEnricher.EnrichOutcome outcome = enricher.enrich(sir, capture, capture.primaryScreenshot(), "run-6");

        assertTrue(outcome.degraded());
        assertEquals("MODEL_EMPTY_OUTPUT", outcome.errorCode());
    }

    @Test
    void disabledOrMissingPortDegradesWithoutCallingModel() {
        UrlCaptureResult capture = canvasCapture();

        // 配置关闭
        UrlSettings disabled = settings();
        disabled.setVlmEnrichEnabled(false);
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort().enqueueText(SUCCESS_JSON);
        SirDocument sir1 = builder.build(capture, 1440, 900).sir();
        UrlVlmEnricher.EnrichOutcome outcome1 = new UrlVlmEnricher(vlm, disabled)
                .enrich(sir1, capture, capture.primaryScreenshot(), "run-7");
        assertTrue(outcome1.degraded());
        assertEquals("VLM_DISABLED", outcome1.errorCode());
        assertEquals(UrlConstants.MODE_DOM_ONLY, outcome1.mode());
        assertTrue(vlm.requests.isEmpty(), "配置关闭时不得调用模型");

        // 无可用端口（未接入 ModelGateway）
        SirDocument sir2 = builder.build(capture, 1440, 900).sir();
        UrlVlmEnricher.EnrichOutcome outcome2 = new UrlVlmEnricher((VisionVlmPort) null, settings())
                .enrich(sir2, capture, capture.primaryScreenshot(), "run-8");
        assertFalse(outcome2.used());
        assertTrue(outcome2.degraded());
        assertEquals("MODEL_CAPABILITY_UNAVAILABLE", outcome2.errorCode());
        assertEquals(UrlConstants.MODE_DOM_ONLY, outcome2.mode());
    }

    @Test
    void vlmCannotInventChartsOutsideCandidatesOrInjectScripts() {
        UrlCaptureResult capture = canvasCapture();
        SirDocument sir = builder.build(capture, 1440, 900).sir();
        String outsideCandidate = "{\"charts\":[{\"id\":\"not-a-candidate\",\"type\":\"pie\",\"title\":\"伪造图表\"}],"
                + "\"archetype\":\"dashboard\",\"semantics\":{\"icons\":[\"<script>alert(1)</script>\"]},\"notes\":\"x\"}";
        UrlTestSupport.FakeVlmPort vlm = new UrlTestSupport.FakeVlmPort().enqueueText(outsideCandidate);
        UrlVlmEnricher.EnrichOutcome first = new UrlVlmEnricher(vlm, settings())
                .enrich(sir, capture, capture.primaryScreenshot(), "run-9");
        assertTrue(first.used());
        assertEquals(0, first.chartsAdded(), "候选之外 id 的图表不得被新增");
        assertTrue(sir.allChildren().stream().noneMatch(c -> c.getChart() != null
                && "pie".equals(c.getChart().getType()) && "伪造图表".equals(c.getChart().getTitle())));
        @SuppressWarnings("unchecked")
        Map<String, Object> firstVlm = (Map<String, Object>) sir.getPerception().get("vlm");
        @SuppressWarnings("unchecked")
        Map<String, Object> firstSemantics = (Map<String, Object>) firstVlm.get("semantics");
        @SuppressWarnings("unchecked")
        List<String> firstIcons = (List<String>) firstSemantics.get("icons");
        assertTrue(firstIcons.isEmpty(), "含脚本特征的语义文本必须被净化");

        String badTypeAndArchetype = "{\"charts\":[{\"id\":\"canvas-1\",\"type\":\"unknown\",\"title\":\"x\"}],"
                + "\"archetype\":\"not-an-archetype\",\"semantics\":{\"icons\":[\"搜索\"]},\"notes\":\"ok\"}";
        UrlTestSupport.FakeVlmPort vlm2 = new UrlTestSupport.FakeVlmPort().enqueueText(badTypeAndArchetype);
        SirDocument sir2 = builder.build(capture, 1440, 900).sir();
        String beforeArchetype = sir2.getPage().getArchetype();
        UrlVlmEnricher.EnrichOutcome outcome = new UrlVlmEnricher(vlm2, settings())
                .enrich(sir2, capture, capture.primaryScreenshot(), "run-10");
        assertTrue(outcome.used());
        assertEquals(0, outcome.chartsAdded(), "非法图表类型不得注入");
        assertTrue(sir2.allChildren().stream().noneMatch(c -> "chart".equals(c.getCatalogType())
                && c.getChart() != null && "unknown".equals(c.getChart().getType())));
        assertEquals(beforeArchetype, sir2.getPage().getArchetype(), "不在白名单的 archetype 不得写入");

        // 无图表候选的页面：模型返回 id 不在候选内也不得新增（无候选时返回空数组）
        UrlCaptureResult plain = UrlTestSupport.sampleCapture(false);
        SirDocument sir3 = builder.build(plain, 1440, 900).sir();
        UrlTestSupport.FakeVlmPort vlm3 = new UrlTestSupport.FakeVlmPort().enqueueText(SUCCESS_JSON);
        UrlVlmEnricher.EnrichOutcome outcome3 = new UrlVlmEnricher(vlm3, settings())
                .enrich(sir3, plain, plain.primaryScreenshot(), "run-11");
        assertTrue(outcome3.used());
        assertEquals(0, outcome3.chartsAdded());
        assertTrue(sir3.allChildren().stream().noneMatch(c -> "vlm-canvas-1".equals(c.getId())));
    }

    /** 带 code() 的异常（模拟 VisionException 的错误码反射读取路径）。 */
    private static class CodeException extends RuntimeException {
        private final String code;

        CodeException(String code) {
            super("model unavailable");
            this.code = code;
        }

        public String code() {
            return code;
        }
    }
}
