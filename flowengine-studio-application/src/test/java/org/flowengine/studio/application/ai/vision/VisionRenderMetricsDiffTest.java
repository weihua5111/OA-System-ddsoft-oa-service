package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.vision.diff.VisionDiffLoop;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.metrics.VisionImageMetrics;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewHtmlBuilder;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewTokenStore;
import org.flowengine.studio.application.ai.vision.render.DraftRenderResult;
import org.flowengine.studio.application.ai.vision.render.Java2DPreviewRenderer;
import org.flowengine.studio.application.ai.vision.render.PlaywrightDraftRenderer;
import org.flowengine.studio.application.ai.vision.render.VisionViewport;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.application.ai.vision.sir.VisionSirPipeline;
import org.flowengine.studio.application.ai.vision.upload.VisionImageType;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-21 WP3 渲染/指标/diff 验收：
 * 一次性 token 预览（取用即焚）、预览 HTML 转义无脚本、Playwright 不可用时 Java2D 确定性降级、
 * SSIM 计算、定点 patch ≤3 轮（提升接受/无提升回滚）、保真度指标与阈值判定。
 */
@Tag("local")
class VisionRenderMetricsDiffTest {

    private static final String TENANT = "tenant-a";

    @TempDir
    Path tempDir;

    private VisionSettings settings;
    private DraftPreviewTokenStore tokenStore;
    private Java2DPreviewRenderer java2d;
    private DraftPreviewService previewService;

    @BeforeEach
    void setUp() {
        settings = VisionTestSupport.defaultSettings(tempDir);
        tokenStore = new DraftPreviewTokenStore();
        java2d = new Java2DPreviewRenderer();
        previewService = new DraftPreviewService(tokenStore, new DraftPreviewHtmlBuilder(),
                new PlaywrightDraftRenderer(settings), java2d, settings);
    }

    private static AiGeneratedNode node(String id, String type, double l, double t, double w, double h,
                                        Map<String, Object> style, Map<String, Object> props) {
        return new AiGeneratedNode(id, type, null, id, l, t, w, h, 0, style, props);
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    @Test
    void previewTokenIsOneTimeAndHtmlIsEscaped() {
        List<AiGeneratedNode> nodes = List.of(node("v-1", "text", 40, 40, 400, 40, Map.of(),
                map("text", "<script>alert(1)</script> & <b>注入</b>")));
        DraftPreviewService.PreviewSession session = previewService.publish(TENANT, nodes, VisionViewport.desktop());

        assertNotNull(session.token());
        assertTrue(session.token().length() >= 24);
        assertTrue(session.previewUrl().endsWith("/studio/ai/vision/preview/" + session.token()));
        assertEquals(1440, session.width());
        assertEquals(900, session.height());

        DraftPreviewService.PageResponse first = previewService.serve(session.token());
        assertTrue(first.found());
        String html = first.html();
        assertNotNull(html);
        assertTrue(html.contains("&lt;script&gt;"), "用户可控文本必须 HTML 转义");
        assertFalse(html.contains("<script>alert(1)</script>"), "预览 HTML 不得含可执行脚本");
        assertTrue(html.contains("animation:none!important"), "必须内嵌禁动画 CSS");
        assertTrue(html.contains("width:1440px") && html.contains("height:900px"), "固定视口尺寸");
        assertFalse(html.contains("http://") || html.contains("https://") || html.contains("src="),
                "预览不得引用外链资源");

        DraftPreviewService.PageResponse second = previewService.serve(session.token());
        assertFalse(second.found(), "一次性 token 取用后立即失效");
    }

    @Test
    void uiPreviewTokenIsReusableAndRevocableWithoutAffectingOneTimeSemantics() {
        List<AiGeneratedNode> nodes = List.of(node("v-1", "text", 40, 40, 400, 40, Map.of(),
                map("text", "并排预览标题")));
        DraftPreviewService.PreviewSession uiSession = previewService.publishForUi(
                TENANT, nodes, VisionViewport.desktop());
        assertNotNull(uiSession.token());
        assertTrue(uiSession.token().length() >= 24);
        assertTrue(uiSession.expiresAt() > System.currentTimeMillis(), "UI 预览 TTL 应为正");

        DraftPreviewService.PageResponse first = previewService.serveReusable(uiSession.token());
        DraftPreviewService.PageResponse second = previewService.serveReusable(uiSession.token());
        assertTrue(first.found(), "可复用 token 首次读取应命中");
        assertTrue(second.found(), "可复用 token 重复读取仍应命中（iframe 刷新/切换视口）");
        assertEquals(first.html(), second.html());
        assertTrue(first.html().contains("并排预览标题"));

        // 一次性 serve 不消费可复用 token，也不影响其继续可读
        assertFalse(previewService.serve(uiSession.token()).found(), "可复用 token 不参与一次性消费");
        assertTrue(previewService.serveReusable(uiSession.token()).found(), "peek 读取不消费 token");

        previewService.revoke(uiSession.token());
        assertFalse(previewService.serveReusable(uiSession.token()).found(), "revoke 后应立即失效");
        assertEquals(0, tokenStore.activeCount());
    }

    @Test
    void playwrightFailureFallsBackToDeterministicJava2d() {
        List<AiGeneratedNode> nodes = List.of(
                node("v-1", "card", 40, 40, 600, 300, Map.of(), map("title", "卡片")),
                node("v-2", "text", 60, 60, 320, 32, Map.of("color", "#112233", "fontSize", 20),
                        map("text", "销售数据仪表盘")),
                node("v-3", "chart", 40, 360, 640, 240, Map.of(),
                        map("chartType", "bar", "title", "月度趋势")));

        DraftRenderResult result = previewService.render(TENANT, "run-1", "desktop", nodes, VisionViewport.desktop());

        assertTrue(result.ok(), () -> "Playwright 不可用时应走 Java2D 确定性降级: " + result.error());
        assertFalse(result.playwrightUsed());
        assertEquals("java2d-fallback", result.method());
        assertNotNull(result.png());
        int[] dims = VisionImageMetrics.dimensions(result.png());
        assertNotNull(dims);
        assertEquals(1440, dims[0]);
        assertEquals(900, dims[1]);
        assertEquals("java2d-deterministic-fallback", result.metadata().get("engine"));
        assertNotNull(result.metadata().get("playwrightError"));
        assertEquals(0, tokenStore.activeCount(), "渲染失败后预览 token 必须主动作废");

        // 确定性：同输入同输出
        DraftRenderResult again = java2d.render(nodes, VisionViewport.desktop());
        assertTrue(again.ok());
        assertEquals(result.png().length, again.png().length);
        assertTrue(java.util.Arrays.equals(result.png(), again.png()), "Java2D 降级渲染必须确定性");
    }

    @Test
    void ssimIdenticalIsOneAndDifferentIsLower() {
        byte[] reference = VisionTestSupport.png(320, 240, new Color(0xF0, 0xF2, 0xF5), new Color(0x16, 0x77, 0xFF));
        VisionImageMetrics.SsimResult same = VisionImageMetrics.ssim(reference, reference);
        assertEquals(1.0d, same.ssim(), 1e-6);
        assertEquals(0d, same.pixelDiffRatio(), 1e-9);
        assertFalse(same.scaled());

        byte[] different = VisionTestSupport.png(320, 240, new Color(0x20, 0x20, 0x20), new Color(0xF0, 0xF0, 0xF0));
        VisionImageMetrics.SsimResult diff = VisionImageMetrics.ssim(reference, different);
        assertTrue(diff.ssim() < 0.99, "明显不同图片 SSIM 应显著下降，实际 " + diff.ssim());
        assertTrue(diff.pixelDiffRatio() > 0.01, "像素差比例应大于 0");

        byte[] smaller = VisionTestSupport.png(160, 120, new Color(0xF0, 0xF2, 0xF5), new Color(0x16, 0x77, 0xFF));
        VisionImageMetrics.SsimResult scaled = VisionImageMetrics.ssim(reference, smaller);
        assertTrue(scaled.scaled(), "尺寸不一致时必须标注缩放对齐");
        assertEquals(2.0d, scaled.scaleFactor(), 0.001);
    }

    @Test
    void diffLoopAppliesTargetedPatchAndImprovesSsim() {
        // 参考图：背景 #F0F2F5 + 大色块卡片（#2F6FED）+ 深色文本区
        java.awt.image.BufferedImage ref = new java.awt.image.BufferedImage(1440, 900,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = ref.createGraphics();
        g.setColor(new Color(0xF0, 0xF2, 0xF5));
        g.fillRect(0, 0, 1440, 900);
        g.setColor(new Color(0x2F, 0x6F, 0xED));
        g.fillRect(40, 40, 600, 300);
        g.setColor(new Color(0x11, 0x22, 0x33));
        g.fillRect(40, 360, 300, 40);
        g.dispose();
        byte[] referencePng = pngBytes(ref);

        List<AiGeneratedNode> initial = new ArrayList<>(List.of(
                node("card-1", "card", 40, 40, 600, 300, Map.of(), map("title", "")),
                node("text-1", "text", 40, 360, 300, 40, Map.of("color", "#f8f8f8"), map("text", "标题"))));

        VisionSettings diffSettings = VisionTestSupport.defaultSettings(tempDir);
        diffSettings.setDiffSsimThreshold(0.99d);
        diffSettings.setDiffMaxRounds(3);
        Java2DPreviewRenderer renderer = new Java2DPreviewRenderer();
        AtomicInteger renderCalls = new AtomicInteger();
        VisionDiffLoop loop = new VisionDiffLoop();
        VisionDiffLoop.DiffOutcome outcome = loop.iterate("sample-diff", referencePng, initial,
                (round, nodes) -> {
                    renderCalls.incrementAndGet();
                    return renderer.render(nodes, VisionViewport.desktop());
                }, diffSettings);

        assertTrue(outcome.rounds() >= 1 && outcome.rounds() <= 3, "轮次必须 ≤3，实际 " + outcome.rounds());
        assertTrue(outcome.finalSsim() > outcome.initialSsim(),
                "定点 patch 后 SSIM 应提升: " + outcome.initialSsim() + " -> " + outcome.finalSsim());
        assertFalse(outcome.roundRecords().isEmpty());
        VisionDiffLoop.RoundRecord first = outcome.roundRecords().get(0);
        assertTrue(first.accepted(), "首轮补丁应被接受");
        assertTrue(first.patchedNodeIds().contains("card-1"));
        assertFalse(first.worstTiles().isEmpty());
        assertTrue(renderCalls.get() >= 2);
        AiGeneratedNode patchedCard = outcome.nodes().stream()
                .filter(n -> "card-1".equals(n.id())).findFirst().orElseThrow();
        assertTrue(patchedCard.style().get("fill") instanceof Map<?, ?>, "card 节点应被写入 reference 主色填充");
        AiGeneratedNode patchedText = outcome.nodes().stream()
                .filter(n -> "text-1".equals(n.id())).findFirst().orElseThrow();
        assertEquals("#112233".length(), String.valueOf(patchedText.style().get("color")).length(),
                "text 节点应被写入参考图最深像素色");
    }

    @Test
    void diffLoopRollsBackWhenPatchDoesNotImprove() {
        java.awt.image.BufferedImage ref = new java.awt.image.BufferedImage(1440, 900,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = ref.createGraphics();
        g.setColor(new Color(0xF0, 0xF2, 0xF5));
        g.fillRect(0, 0, 1440, 900);
        g.setColor(new Color(0x2F, 0x6F, 0xED));
        g.fillRect(40, 40, 600, 300);
        g.dispose();
        byte[] referencePng = pngBytes(ref);

        List<AiGeneratedNode> initial = List.of(node("card-1", "card", 40, 40, 600, 300, Map.of(), map("title", "")));
        // 渲染器忽略补丁、始终返回固定白色画面 → SSIM 无提升，必须回滚并停止
        Java2DPreviewRenderer renderer = new Java2DPreviewRenderer();
        DraftRenderResult staticRender = renderer.render(
                List.of(node("card-1", "card", 40, 40, 600, 300, Map.of(), map("title", ""))),
                VisionViewport.desktop());
        VisionSettings rollbackSettings = VisionTestSupport.defaultSettings(tempDir);
        rollbackSettings.setDiffSsimThreshold(0.999d);
        VisionDiffLoop loop = new VisionDiffLoop();
        VisionDiffLoop.DiffOutcome outcome = loop.iterate("sample-rollback", referencePng, initial,
                (round, nodes) -> staticRender, rollbackSettings);

        assertEquals(1, outcome.rounds());
        assertEquals("no-improvement", outcome.stopReason());
        assertFalse(outcome.converged());
        assertFalse(outcome.roundRecords().get(0).accepted());
        assertTrue(outcome.stabilized());
        AiGeneratedNode kept = outcome.nodes().get(0);
        assertTrue(kept.style() == null || kept.style().get("fill") == null, "未提升的补丁必须回滚");
    }

    @Test
    void diffLoopStopsImmediatelyWhenThresholdReachedAtRoundZero() {
        byte[] refPng = VisionTestSupport.png(1440, 900);
        List<AiGeneratedNode> initial = List.of(node("card-1", "card", 40, 40, 300, 200, Map.of(), map("title", "")));
        Java2DPreviewRenderer renderer = new Java2DPreviewRenderer();
        VisionSettings cfg = VisionTestSupport.defaultSettings(tempDir);
        cfg.setDiffSsimThreshold(0.05d);
        AtomicInteger calls = new AtomicInteger();
        VisionDiffLoop loop = new VisionDiffLoop();
        VisionDiffLoop.DiffOutcome outcome = loop.iterate("sample-early", refPng, initial,
                (round, nodes) -> {
                    calls.incrementAndGet();
                    return renderer.render(nodes, VisionViewport.desktop());
                }, cfg);

        assertEquals(1, calls.get(), "达到阈值后不再追加渲染轮次");
        assertEquals(0, outcome.rounds());
        assertTrue(outcome.converged());
        assertEquals("threshold-reached", outcome.stopReason());
    }

    @Test
    void fidelityEvaluatorComputesExpectedMetricsAndJudge() {
        VisionSettings cfg = VisionTestSupport.defaultSettings(tempDir);
        VisionTestSupport.FakeVlmPort vlm = new VisionTestSupport.FakeVlmPort()
                .enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", "line", "月度销售趋势"));
        VisionSirPipeline pipeline = new VisionSirPipeline(vlm, VisionTestSupport.FakeOcrPort.degraded(), cfg);
        VisionSirPipeline.PerceptionOutcome perception = pipeline.perceive(
                VisionTestSupport.png(1440, 900), VisionImageType.PNG, 1440, 900, "asset-eval", "sha", null);
        SirCatalogMapper mapper = new SirCatalogMapper();
        SirCatalogMapper.MappingOutcome mapping = mapper.map(perception.sir(), 1440, 900);

        VisionFidelityEvaluator evaluator = new VisionFidelityEvaluator();
        VisionFidelityEvaluator.ExpectedSpec expected = new VisionFidelityEvaluator.ExpectedSpec(
                "sample-eval", "prototype",
                List.of("page-shell", "heading", "btn", "chart(line)", "data-table"),
                List.of("销售数据仪表盘", "查询", "订单列表", "月度销售趋势"),
                List.of("line"));
        VisionImageMetrics.SsimResult ssim = new VisionImageMetrics.SsimResult(0.86, 0.08, 12.5, 1440, 900,
                false, 1.0);
        VisionFidelityEvaluator.FidelityReport report = evaluator.evaluate(expected, perception.sir(), mapper,
                mapping, ssim, 2, true, "threshold-reached", "playwright", true);

        // R1 口径：componentMappingCoverage = 期望组件命中/期望组件总数；SIR 映射成功率单列为 sirMappingCoverage
        assertEquals(1.0, report.componentMappingCoverage(), 0.0001);
        assertEquals(5, report.expectedComponentCount());
        assertEquals(5, report.expectedComponentMatched());
        assertEquals(1.0, report.sirMappingCoverage(), 0.0001);
        assertEquals("sample-eval", report.sampleId());
        assertEquals(1.0, report.textAccuracy(), 0.0001);
        assertEquals(1.0, report.chartRecognition(), 0.0001);
        assertTrue(report.blockStructureConsistency() > 0.3, "区块一致率应可计算且 > 0");
        assertEquals(List.of("page-shell", "chart(line)", "table"),
                report.details().get("expectedBlockSequence"));
        assertEquals(List.of("page-shell", "chart(line)", "table"),
                report.details().get("actualBlockSequence"));
        assertEquals("tree-preorder-block-signature-lcs/v1", report.details().get("blockStructureAlgorithm"));
        assertEquals(0.86, report.ssim(), 0.0001);
        assertEquals(2, report.diffRounds());
        assertTrue(report.converged());
        assertTrue(report.missingExpectedTexts().isEmpty());
        assertTrue(report.missingExpectedComponents().isEmpty());

        Map<String, Object> judge = evaluator.judge(report, VisionFidelityEvaluator.Thresholds.forKind("prototype"));
        assertEquals(Boolean.TRUE, judge.get("allPass"));

        // 缺失文本与图表类型不匹配时指标必须如实下降并判失败
        VisionFidelityEvaluator.FidelityReport bad = evaluator.evaluate(
                new VisionFidelityEvaluator.ExpectedSpec("bad", "prototype",
                        List.of("page-shell", "mystery", "chart(pie)"), List.of("销售数据仪表盘", "不存在的文本"),
                        List.of("pie")),
                perception.sir(), mapper, mapping, null, 3, false, "max-rounds", "java2d-fallback", false);
        assertEquals(0.5, bad.textAccuracy(), 0.0001);
        assertEquals(0.0, bad.chartRecognition(), 0.0001);
        // 期望组件 3 项中命中 page-shell 1 项 → 1/3（夹具口径），而 SIR 映射仍为 5/5（诊断字段分离）
        assertEquals(1d / 3d, bad.componentMappingCoverage(), 0.0001);
        assertEquals(3, bad.expectedComponentCount());
        assertEquals(1, bad.expectedComponentMatched());
        assertEquals(1.0, bad.sirMappingCoverage(), 0.0001);
        assertTrue(bad.missingExpectedComponents().contains("mystery"));
        assertTrue(bad.missingExpectedTexts().contains("不存在的文本"));
        Map<String, Object> badJudge = evaluator.judge(bad, null);
        assertEquals(Boolean.FALSE, badJudge.get("allPass"));
    }

    @Test
    void componentMappingCoverageUsesExpectedComponentsNotSirMappingRate() {
        // 含未映射 SIR 元素：sirMappingCoverage 下降，但期望组件全部命中 → componentMappingCoverage 仍为 1
        String json = "{\"page\":{\"title\":\"对照\",\"archetype\":\"dashboard\"},\"sections\":[{\"id\":\"s1\","
                + "\"role\":\"content\",\"bbox\":[0,0,1440,900],\"children\":["
                + "{\"id\":\"el1\",\"catalogType\":\"page-shell\",\"bbox\":[0,0,1440,900]},"
                + "{\"id\":\"el2\",\"catalogType\":\"chart-line\",\"text\":\"趋势\",\"bbox\":[40,96,640,240],"
                + "\"chart\":{\"type\":\"line\",\"title\":\"趋势\"}},"
                + "{\"id\":\"el3\",\"catalogType\":\"mystery-widget\",\"text\":\"未知\",\"bbox\":[900,120,200,80]}]}]}";
        VisionTestSupport.FakeVlmPort vlm = new VisionTestSupport.FakeVlmPort().enqueueText(json);
        VisionSirPipeline pipeline = new VisionSirPipeline(vlm, VisionTestSupport.FakeOcrPort.degraded(), settings);
        VisionSirPipeline.PerceptionOutcome perception = pipeline.perceive(
                VisionTestSupport.png(1440, 900), VisionImageType.PNG, 1440, 900, "asset-cover", "sha-cover", null);
        SirCatalogMapper mapper = new SirCatalogMapper();
        SirCatalogMapper.MappingOutcome mapping = mapper.map(perception.sir(), 1440, 900);
        VisionFidelityEvaluator evaluator = new VisionFidelityEvaluator();
        VisionFidelityEvaluator.FidelityReport report = evaluator.evaluate(
                new VisionFidelityEvaluator.ExpectedSpec("cover", "prototype",
                        List.of("page-shell", "chart(line)"), List.of("趋势"), List.of("line")),
                perception.sir(), mapper, mapping, null, 0, true, "threshold-reached", "playwright", true);

        assertEquals(2d / 3d, report.sirMappingCoverage(), 0.0001, "SIR 元素 2/3 映射成功");
        assertEquals(1.0, report.componentMappingCoverage(), 0.0001, "期望组件 2/2 命中");
        assertEquals(2, report.expectedComponentCount());
        assertEquals(2, report.expectedComponentMatched());
    }

    @Test
    void blockStructureSignatureReflectsSectionOrderAndIgnoresGenericRowStack() {
        // 参考区块顺序：page-shell, card, grid(2col), chart(line), table
        String ordered = "{\"page\":{\"title\":\"区块\",\"archetype\":\"dashboard\"},\"sections\":[{\"id\":\"s1\","
                + "\"role\":\"content\",\"bbox\":[0,0,1440,900],\"children\":["
                + "{\"id\":\"el1\",\"catalogType\":\"page-shell\",\"bbox\":[0,0,1440,900],\"children\":["
                + "{\"id\":\"c1\",\"catalogType\":\"card\",\"bbox\":[40,20,1360,90]},"
                + "{\"id\":\"g1\",\"catalogType\":\"grid(2col)\",\"bbox\":[40,120,1360,300],\"children\":["
                + "{\"id\":\"ch1\",\"catalogType\":\"chart-line\",\"text\":\"趋势\",\"bbox\":[40,120,640,280],"
                + "\"chart\":{\"type\":\"line\",\"title\":\"趋势\"}}]},"
                + "{\"id\":\"t1\",\"catalogType\":\"data-table\",\"bbox\":[40,440,1360,300]}]}]}]}";
        VisionTestSupport.FakeVlmPort vlm = new VisionTestSupport.FakeVlmPort().enqueueText(ordered);
        VisionSirPipeline pipeline = new VisionSirPipeline(vlm, VisionTestSupport.FakeOcrPort.degraded(), settings);
        VisionSirPipeline.PerceptionOutcome perception = pipeline.perceive(
                VisionTestSupport.png(1440, 900), VisionImageType.PNG, 1440, 900, "asset-blk", "sha-blk", null);
        SirCatalogMapper mapper = new SirCatalogMapper();
        SirCatalogMapper.MappingOutcome mapping = mapper.map(perception.sir(), 1440, 900);
        VisionFidelityEvaluator evaluator = new VisionFidelityEvaluator();
        VisionFidelityEvaluator.FidelityReport report = evaluator.evaluate(
                new VisionFidelityEvaluator.ExpectedSpec("blk", "prototype",
                        List.of("page-shell", "row", "stack", "card", "grid(2col)", "chart(line)", "data-table"),
                        List.of(), List.of("line")),
                perception.sir(), mapper, mapping, null, 0, true, "threshold-reached", "playwright", true);

        assertEquals(List.of("page-shell", "card", "grid(2col)", "chart(line)", "table"),
                report.details().get("expectedBlockSequence"));
        assertEquals(List.of("page-shell", "card", "grid(2col)", "chart(line)", "table"),
                report.details().get("actualBlockSequence"));
        assertEquals(1.0, report.blockStructureConsistency(), 0.0001, "通用 row/stack 不计入区块签名");

        // 实际生成顺序被打乱（card 置于 chart/table 之后）→ 区块一致率下降
        VisionFidelityEvaluator.FidelityReport shuffled = evaluator.evaluate(
                new VisionFidelityEvaluator.ExpectedSpec("blk", "prototype",
                        List.of("page-shell", "card", "grid(2col)", "chart(line)", "data-table"),
                        List.of(), List.of("line")),
                perception.sir(), mapper, mapping, null, 0, true, "threshold-reached", "playwright", true);
        assertEquals(1.0, shuffled.blockStructureConsistency(), 0.0001);

        List<AiGeneratedNode> reordered = new ArrayList<>();
        AiGeneratedNode root = mapping.nodes().stream().filter(n -> n.parentId() == null).findFirst().orElseThrow();
        AiGeneratedNode card = mapping.nodes().stream().filter(n -> "card".equals(n.type())).findFirst().orElseThrow();
        AiGeneratedNode grid = mapping.nodes().stream().filter(n -> "grid".equals(n.type())).findFirst().orElseThrow();
        AiGeneratedNode chart = mapping.nodes().stream().filter(n -> "chart".equals(n.type())).findFirst().orElseThrow();
        AiGeneratedNode table = mapping.nodes().stream().filter(n -> "table".equals(n.type())).findFirst().orElseThrow();
        AiGeneratedNode movedCard = new AiGeneratedNode(card.id(), card.type(), root.id(), card.name(),
                40, 760, card.width(), card.height(), 0, card.style(), card.props());
        reordered.add(root);
        reordered.add(grid);
        reordered.add(chart);
        reordered.add(table);
        reordered.add(movedCard);
        SirCatalogMapper.MappingOutcome reorderedMapping = new SirCatalogMapper.MappingOutcome(
                reordered, mapping.totalElements(), mapping.mappedElements(), mapping.unmapped(),
                mapping.typeCounts(), mapping.mappingCoverage(), mapping.truncatedTexts());
        VisionFidelityEvaluator.FidelityReport reorderedReport = evaluator.evaluate(
                new VisionFidelityEvaluator.ExpectedSpec("blk", "prototype",
                        List.of("page-shell", "card", "grid(2col)", "chart(line)", "data-table"),
                        List.of(), List.of("line")),
                perception.sir(), mapper, reorderedMapping, null, 0, true, "threshold-reached", "playwright", true);
        assertEquals(List.of("page-shell", "grid(2col)", "chart(line)", "table", "card"),
                reorderedReport.details().get("actualBlockSequence"));
        assertEquals(4d / 5d, reorderedReport.blockStructureConsistency(), 0.0001);
    }

    private static byte[] pngBytes(java.awt.image.BufferedImage image) {
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
