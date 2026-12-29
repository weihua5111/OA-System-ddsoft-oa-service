package org.flowengine.studio.application.ai.url;

import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.validation.StudioAiOutputValidator;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.application.ai.vision.diff.VisionDiffLoop;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewHtmlBuilder;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewTokenStore;
import org.flowengine.studio.application.ai.vision.render.Java2DPreviewRenderer;
import org.flowengine.studio.application.ai.vision.render.PlaywrightDraftRenderer;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-22 端到端编排验收（不依赖 Spring/数据库/真实外网；真实复用 AI-21 公共映射/编译/视觉 diff 组件）：
 * 受控抓取（Fake 端口）→ DOM 为主 SIR → VLM 补充/降级 → SirCatalogMapper → VisionDocumentCompiler（AI-11 严格校验）→
 * VisionDiffLoop（Java2D 降级预览 + 定点 patch ≤3 轮）→ 多视口检查 → 保真度指标 → run 记录
 * （intent=CLONE_URL / referenceType=URL / referenceRef 脱敏 / fidelityJson / 无 base64/敏感查询串）。
 */
@Tag("local")
class UrlClonePipelineTest {

    private static final String TENANT = "tenant-a";
    private static final Long USER = 1001L;
    private static final String URL_WITH_SECRET = "https://example.com/fixture?token=secret&user=abc#frag";
    private static final String SANITIZED_URL = "https://example.com/fixture";

    private static final String VLM_SUCCESS_JSON = "{\"charts\":[{\"id\":\"canvas-1\",\"type\":\"bar\","
            + "\"title\":\"销量图\",\"series\":[\"销量\"],\"categories\":[\"A\",\"B\"]}],"
            + "\"archetype\":\"dashboard\",\"semantics\":{\"icons\":[\"搜索\"],\"sections\":[\"顶部筛选\"]},"
            + "\"notes\":\"补充完成\"}";

    @TempDir
    Path tempDir;

    private UrlSettings urlSettings;
    private VisionSettings visionSettings;
    private UrlTestSupport.FakeCapturePort capturePort;
    private UrlTestSupport.FakeVlmPort vlm;
    private UrlTestSupport.InMemoryGenerationRepository repo;
    private UrlRunRegistry registry;
    private SirCatalogMapper mapper;
    private DraftPreviewService previewService;
    private VisionDocumentCompiler documentCompiler;
    private StudioAiUrlApplicationService service;

    @BeforeEach
    void setUp() {
        urlSettings = UrlTestSupport.defaultSettings();
        visionSettings = new VisionSettings();
        visionSettings.setPlaywrightScript(tempDir.resolve("no-such-render-script.mjs").toString());
        visionSettings.setRenderJavaFallback(true);
        visionSettings.setPreviewBaseUrl("http://127.0.0.1:1");
        visionSettings.setPreviewTokenTtlMs(60_000L);
        visionSettings.setVlmMaxTokens(1024);
        visionSettings.setNodeCommand("node");
        capturePort = new UrlTestSupport.FakeCapturePort().result(UrlTestSupport.sampleCapture(true));
        vlm = new UrlTestSupport.FakeVlmPort();
        repo = new UrlTestSupport.InMemoryGenerationRepository();
        registry = new UrlRunRegistry();
        mapper = new SirCatalogMapper();
        previewService = new DraftPreviewService(new DraftPreviewTokenStore(), new DraftPreviewHtmlBuilder(),
                new PlaywrightDraftRenderer(visionSettings), new Java2DPreviewRenderer(), visionSettings);
        documentCompiler = new VisionDocumentCompiler(new StrictGenerationValidatorAdapter(),
                StudioAiOutputValidator.defaultValidator());
        service = buildService();
    }

    private StudioAiUrlApplicationService buildService() {
        StudioAiUrlApplicationService built = new StudioAiUrlApplicationService(
                urlSettings,
                new UrlPolicyService(urlSettings),
                new UrlSecurityPolicy(urlSettings, host -> List.of("93.184.216.34")),
                capturePort,
                new UrlDomSirBuilder(mapper),
                new UrlVlmEnricher(vlm, urlSettings),
                mapper,
                documentCompiler,
                new VisionDiffLoop(),
                previewService,
                new VisionFidelityEvaluator(),
                registry,
                vlm,
                visionSettings);
        built.setGenerationRepository(repo);
        return built;
    }

    @Test
    void fullCloneRunProducesSirDocumentMetricsAndAuditedRun() {
        vlm.enqueueText(VLM_SUCCESS_JSON);
        VisionFidelityEvaluator.ExpectedSpec expected = new VisionFidelityEvaluator.ExpectedSpec(
                "url-fixture", "url",
                List.of("page-shell", "heading", "button", "data-table", "chart(line)"),
                List.of("示例复刻页面", "查询", "订单列表", "月度趋势"),
                List.of("line", "bar"));
        UrlRunCommand command = new UrlRunCommand(TENANT, USER, false, 77L, null, URL_WITH_SECRET,
                "复刻这个页面", true, true, expected, "sess-1", null);

        UrlRunResult result = service.run(command);

        // 抓取入参：校验后原 URL 传给 worker（脱敏只用于记录/摘要）
        assertEquals(1, capturePort.requests.size());
        UrlCaptureRequest captureRequest = capturePort.requests.get(0);
        assertEquals(TENANT, captureRequest.tenantId());
        assertEquals(USER, captureRequest.userId());
        assertEquals(URL_WITH_SECRET, captureRequest.url());

        assertEquals("SUCCEEDED", result.status());
        assertEquals(SANITIZED_URL, result.requestedUrl());
        assertEquals(SANITIZED_URL, result.finalUrl());
        assertEquals(UrlConstants.MODE_DOM_PLUS_VLM, result.mode());
        assertFalse(result.degraded());
        assertNotNull(result.modelKey());
        assertTrue(result.modelKey().contains("deepseek-v4.1-flash-1214"), "run 记录必须写入实际模型: " + result.modelKey());
        assertEquals("vision-primary-deepseek-v4.1-flash-1214", result.endpoint());
        assertEquals("deepseek-v4.1-flash-1214", result.model());

        // SIR → Catalog → UI Document：DOM 为主 + VLM 补充图表
        assertNotNull(result.sir());
        assertEquals("Example Fixture", result.sir().getPage().getTitle());
        assertEquals("dashboard", result.sir().getPage().getArchetype());
        assertTrue(result.sir().getUnmapped().stream().anyMatch(u -> "iframe-1".equals(u.getElementId())));
        assertTrue(result.sir().getUnmapped().stream().noneMatch(u -> "canvas-1".equals(u.getElementId())));
        assertNotNull(result.mapping());
        assertEquals(1.0d, result.mapping().mappingCoverage(), 0.0001d);
        assertTrue(result.mapping().typeCounts().containsKey("chart"));
        assertTrue(result.mapping().typeCounts().containsKey("table"));
        assertTrue(result.mapping().typeCounts().containsKey("button"));
        assertTrue(result.mapping().typeCounts().containsKey("input"));
        assertFalse(result.nodes().isEmpty());
        assertNotNull(result.compiledDocument());
        assertTrue(result.compiledDocument().path("nodes").size() >= result.nodes().size());
        assertEquals(0, result.compileRepairRounds());
        assertFalse(result.compileRepaired());

        // 视觉 diff：Java2D 降级预览（未配置真实渲染脚本），定点 patch 轮次 ≤3
        VisionDiffLoop.DiffOutcome diff = result.diffOutcome();
        assertNotNull(diff);
        assertTrue(diff.rounds() >= 0 && diff.rounds() <= 3, "视觉 diff 轮次必须 ≤3，实际=" + diff.rounds());
        assertNotNull(diff.lastRender());
        assertEquals("java2d-fallback", diff.lastRender().method());
        assertTrue(diff.lastRender().ok());
        assertFalse(diff.lastRender().playwrightUsed());

        // 多视口检查：tablet 768×900 / mobile 390×900
        assertNotNull(result.multiViewport());
        assertTrue(result.multiViewport().containsKey("tablet"));
        assertTrue(result.multiViewport().containsKey("mobile"));
        @SuppressWarnings("unchecked")
        Map<String, Object> tablet = (Map<String, Object>) result.multiViewport().get("tablet");
        @SuppressWarnings("unchecked")
        Map<String, Object> mobile = (Map<String, Object>) result.multiViewport().get("mobile");
        assertEquals("768x900", tablet.get("viewport"));
        assertEquals("390x900", mobile.get("viewport"));
        assertEquals(Boolean.TRUE, tablet.get("ok"));
        assertEquals(Boolean.TRUE, mobile.get("ok"));
        assertEquals("java2d-fallback", tablet.get("method"));
        assertTrue(tablet.containsKey("ssim"), "应对比抓取的多视口参考截图计算 SSIM");
        assertTrue(mobile.containsKey("ssim"));

        // 保真度指标（AI-24 期望标注口径，阈值不放宽）
        VisionFidelityEvaluator.FidelityReport fidelity = result.fidelity();
        assertNotNull(fidelity);
        assertEquals("url", fidelity.kind());
        assertEquals("url-fixture", fidelity.sampleId());
        assertEquals(1.0d, fidelity.componentMappingCoverage(), 0.0001d);
        assertEquals(1.0d, fidelity.textAccuracy(), 0.0001d);
        assertEquals(1.0d, fidelity.chartRecognition(), 0.0001d);
        assertTrue(fidelity.blockStructureConsistency() > 0.2d,
                "区块结构一致率应可计算，实际=" + fidelity.blockStructureConsistency());
        assertNotNull(fidelity.ssim());
        assertTrue(fidelity.ssim() >= 0d && fidelity.ssim() <= 1d);
        assertNotNull(fidelity.converged());
        assertNotNull(result.fidelityJudge());
        assertTrue(result.fidelityJudge().containsKey("checks"), "评测运行应输出阈值判定 checks");
        assertTrue(result.fidelityJudge().containsKey("allPass"));
        assertTrue(result.fidelityJudge().get("checks").toString().contains("componentMappingCoverage"));

        // 感知摘要：交互元素映射覆盖率与 DOM 标记
        Map<String, Object> perception = result.perceptionSummary();
        assertEquals(UrlConstants.MODE_DOM_PLUS_VLM, perception.get("mode"));
        assertEquals(Boolean.FALSE, perception.get("degraded"));
        assertEquals(1, perception.get("vlmCalls"));
        assertNotNull(perception.get("sirPerception"));
        @SuppressWarnings("unchecked")
        Map<String, Object> domSummary = (Map<String, Object>) perception.get("dom");
        assertEquals(1.0d, ((Number) domSummary.get("interactiveMappingCoverage")).doubleValue(), 0.0001d);
        assertEquals(3, domSummary.get("interactiveElements"));
        assertEquals(3, domSummary.get("interactiveMapped"));

        Map<String, Object> usage = result.usage();
        assertEquals(120, usage.get("promptTokens"));
        assertEquals(80, usage.get("completionTokens"));
        assertEquals(1, usage.get("vlmCalls"));
        assertEquals(0, usage.get("compileRepairRounds"));
        assertEquals(1234L, usage.get("captureDurationMs"));

        // run 记录：intent=CLONE_URL / referenceType=URL / referenceRef 脱敏 / fidelityJson
        StudioAiGeneration run = repo.selectByRunId(result.runId());
        assertNotNull(run);
        assertEquals("SUCCEEDED", run.getStatus());
        assertEquals("CLONE_URL", run.getIntent());
        assertEquals("URL", run.getReferenceType());
        assertEquals(SANITIZED_URL, run.getReferenceRef());
        assertEquals(77L, run.getProjectId());
        assertTrue(run.getModelKey().contains("deepseek-v4.1-flash-1214"));
        assertNotNull(run.getFidelityJson());
        assertTrue(run.getFidelityJson().contains("componentMappingCoverage"));
        assertTrue(run.getFidelityJson().contains("blockStructureConsistency"));
        assertTrue(run.getFidelityJson().contains("ssim"));
        assertTrue(run.getFidelityJson().contains("converged"));
        assertNotNull(run.getRequestSummaryJson());
        assertTrue(run.getRequestSummaryJson().contains(TENANT));
        assertTrue(run.getRequestSummaryJson().contains(SANITIZED_URL));
        assertNotNull(run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("diff"));
        assertTrue(run.getResultSummaryJson().contains("multiViewport"));
        assertTrue(run.getResultSummaryJson().contains("mapping"));
        assertTrue(run.getResultSummaryJson().contains("DOM_PLUS_VLM"));
        assertEquals(120, run.getPromptTokens());
        assertEquals(80, run.getCompletionTokens());
        assertTrue(run.getLatencyMs() != null && run.getLatencyMs() >= 0);
        assertTrue(run.getRepairCount() == null || run.getRepairCount() <= 2, "AI-11 修复轮上限 2");

        // 审计脱敏：任何摘要/响应都不得出现查询串敏感参数、截图 base64 或 data URL
        for (String json : List.of(run.getFidelityJson(), run.getRequestSummaryJson(), run.getResultSummaryJson(),
                result.toMap().toString(), result.sir().toJson())) {
            assertFalse(json.contains("token=secret"), "摘要不得包含敏感查询参数");
            assertFalse(json.contains("user=abc"));
            assertFalse(json.contains("data:image"), "摘要不得包含图片 data URL");
            assertFalse(json.contains("base64"), "摘要不得包含 base64 字段");
            assertFalse(json.contains("iVBOR"), "摘要不得包含 PNG base64 片段");
        }

        // GET run 摘要可读回（含租户隔离）
        Map<String, Object> runView = service.getRun(TENANT, result.runId());
        assertEquals("SUCCEEDED", runView.get("status"));
        assertEquals("CLONE_URL", runView.get("intent"));
        assertEquals("URL", runView.get("referenceType"));
        assertEquals(SANITIZED_URL, runView.get("referenceRef"));
        assertNotNull(runView.get("fidelity"));
        assertEquals(Boolean.FALSE, runView.get("cancellable"));
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.getRun("tenant-b", result.runId())).code());

        // 已结束任务取消：不命中活动任务、状态不变
        Map<String, Object> cancelView = service.cancel(TENANT, result.runId());
        assertEquals(Boolean.FALSE, cancelView.get("cancelled"));
        assertEquals("SUCCEEDED", cancelView.get("status"));
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.cancel("tenant-b", result.runId())).code());
    }

    @Test
    void vlmUnavailableDegradesToDomOnlyAndReportsHonestly() {
        vlm.failWith(new RuntimeException("gateway down"));
        UrlRunCommand command = new UrlRunCommand(TENANT, USER, false, null, null, SANITIZED_URL,
                null, false, false, null, null, null);

        UrlRunResult result = service.run(command);

        assertEquals("SUCCEEDED", result.status());
        assertTrue(result.degraded());
        assertEquals(UrlConstants.MODE_DOM_ONLY, result.mode());
        assertNull(result.modelKey());
        assertNull(result.endpoint());
        assertNull(result.diffOutcome());
        assertNull(result.multiViewport());
        assertEquals(Boolean.TRUE, result.perceptionSummary().get("degraded"));
        assertEquals(UrlConstants.MODE_DOM_ONLY, result.perceptionSummary().get("mode"));
        // SIR 未新增 VLM 图表，unmapped 保留 canvas-1（不冒充 VLM）
        assertTrue(result.sir().allChildren().stream().noneMatch(c -> "vlm-canvas-1".equals(c.getId())));
        assertTrue(result.sir().getUnmapped().stream().anyMatch(u -> "canvas-1".equals(u.getElementId())));
        assertEquals(UrlConstants.MODE_DOM_ONLY, result.sir().getPerception().get("mode"));
        assertEquals(Boolean.TRUE, ((Map<?, ?>) result.sir().getPerception().get("vlm")).get("degraded"));
        assertNotNull(result.fidelity());
        assertEquals(Boolean.FALSE, result.fidelityJudge().get("evaluated"));
        assertNotNull(result.fidelityJudge().get("note"));

        StudioAiGeneration run = repo.selectByRunId(result.runId());
        assertEquals("SUCCEEDED", run.getStatus());
        assertNull(run.getModelKey());
        assertNotNull(run.getFidelityJson());
        assertTrue(run.getResultSummaryJson().contains("DOM_ONLY"));
        assertTrue(run.getResultSummaryJson().contains("\"degraded\":true"));
        assertTrue(run.getRequestSummaryJson().contains(TENANT));
    }

    @Test
    void blockedUrlFailsFastAndRecordsFailedRun() {
        UrlRunCommand command = new UrlRunCommand(TENANT, USER, false, null, null, "http://127.0.0.1/admin",
                null, true, true, null, null, null);

        UrlException error = assertThrows(UrlException.class, () -> service.run(command));

        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, error.code());
        assertTrue(capturePort.requests.isEmpty(), "安全校验未通过不得调用抓取 worker");
        List<StudioAiGeneration> runs = repo.selectListByCondition(null, null, null, 10);
        assertEquals(1, runs.size());
        StudioAiGeneration run = runs.get(0);
        assertEquals("FAILED", run.getStatus());
        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, run.getErrorCode());
        assertEquals("CLONE_URL", run.getIntent());
        assertEquals("URL", run.getReferenceType());
        assertEquals("http://127.0.0.1/admin", run.getReferenceRef());
        assertNull(run.getModelKey());
    }

    @Test
    void disabledTenantRejectedBeforeAnyRunRecord() {
        urlSettings.setDisabledTenants("tenant-blocked");
        service = buildService();
        UrlRunCommand command = new UrlRunCommand("tenant-blocked", USER, false, null, null, SANITIZED_URL,
                null, true, true, null, null, null);

        UrlException error = assertThrows(UrlException.class, () -> service.run(command));

        assertEquals(UrlConstants.ERR_TENANT_DISABLED, error.code());
        assertTrue(repo.operations.isEmpty(), "租户关闭时不得创建 run 记录");
        assertTrue(capturePort.requests.isEmpty());
    }

    @Test
    void captureFailureMarksRunFailedWithOriginalCode() {
        capturePort.failure(new UrlException(UrlConstants.ERR_ROBOTS_DISALLOWED, "robots.txt 禁止抓取", true));
        UrlRunCommand command = new UrlRunCommand(TENANT, USER, false, null, null, SANITIZED_URL,
                null, false, false, null, null, null);

        UrlException error = assertThrows(UrlException.class, () -> service.run(command));

        assertEquals(UrlConstants.ERR_ROBOTS_DISALLOWED, error.code());
        StudioAiGeneration run = repo.selectListByCondition(null, null, null, 10).get(0);
        assertEquals("FAILED", run.getStatus());
        assertEquals(UrlConstants.ERR_ROBOTS_DISALLOWED, run.getErrorCode());
        assertNull(run.getFidelityJson());
    }

    @Test
    void cancelStopsActiveCaptureAndMarksRunCancelled() throws Exception {
        CountDownLatch captureStarted = new CountDownLatch(1);
        CountDownLatch cancelObserved = new CountDownLatch(1);
        capturePort.handler((request, handle) -> {
            handle.onCancel(cancelObserved::countDown);
            captureStarted.countDown();
            try {
                if (!cancelObserved.await(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("未收到取消信号");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            throw new UrlException(UrlConstants.ERR_CANCELLED, "复刻任务已取消");
        });
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<UrlRunResult> future = pool.submit(() -> service.run(new UrlRunCommand(
                    TENANT, USER, false, null, null, SANITIZED_URL, null, false, false, null, null, null)));
            assertTrue(captureStarted.await(10, TimeUnit.SECONDS), "抓取应已开始");
            String runId = awaitRunId();
            assertEquals(1, registry.activeCount());

            Map<String, Object> cancelView = service.cancel(TENANT, runId);

            assertEquals(Boolean.TRUE, cancelView.get("cancelled"));
            assertEquals("CANCELLING", cancelView.get("status"));
            ExecutionException failure = assertThrows(ExecutionException.class, () -> future.get(10, TimeUnit.SECONDS));
            assertTrue(failure.getCause() instanceof UrlException);
            assertEquals(UrlConstants.ERR_CANCELLED, ((UrlException) failure.getCause()).code());
            StudioAiGeneration run = repo.selectByRunId(runId);
            assertEquals("CANCELLED", run.getStatus());
            assertEquals(UrlConstants.ERR_CANCELLED, run.getErrorCode());
            assertTrue(run.getResultSummaryJson().contains("cancelled"));
            assertEquals(0, registry.activeCount(), "取消后注册表应清理活动任务");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void crossTenantCancelDuringActiveCaptureRejectedWithoutSignallingWorker() throws Exception {
        CountDownLatch captureStarted = new CountDownLatch(1);
        CountDownLatch cancelObserved = new CountDownLatch(1);
        capturePort.handler((request, handle) -> {
            handle.onCancel(cancelObserved::countDown);
            captureStarted.countDown();
            try {
                if (!cancelObserved.await(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("未收到取消信号");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            throw new UrlException(UrlConstants.ERR_CANCELLED, "复刻任务已取消");
        });
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<UrlRunResult> future = pool.submit(() -> service.run(new UrlRunCommand(
                    TENANT, USER, false, null, null, SANITIZED_URL, null, false, false, null, null, null)));
            assertTrue(captureStarted.await(10, TimeUnit.SECONDS), "抓取应已开始");
            String runId = awaitRunId();
            assertEquals(1, registry.activeCount());

            // 跨租户凭 runId 取消：必须按不存在拒绝，且不得终止本地运行中的抓取子进程
            assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                    assertThrows(UrlException.class, () -> service.cancel("tenant-b", runId)).code());
            assertEquals(1, registry.activeCount(), "跨租户取消不得移除活动任务");
            assertFalse(cancelObserved.await(300, TimeUnit.MILLISECONDS), "跨租户取消不得向子进程发取消信号");

            // 本租户取消仍正常生效
            Map<String, Object> cancelView = service.cancel(TENANT, runId);
            assertEquals(Boolean.TRUE, cancelView.get("cancelled"));
            ExecutionException failure = assertThrows(ExecutionException.class, () -> future.get(10, TimeUnit.SECONDS));
            assertEquals(UrlConstants.ERR_CANCELLED, ((UrlException) failure.getCause()).code());
            assertEquals(0, registry.activeCount(), "取消后注册表应清理活动任务");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void cancelNonLocalRunningRunMarksRecordCancelledAndEnforcesTenantAndIntent() {
        StudioAiGeneration remote = new StudioAiGeneration()
                .setRunId("run-remote-1")
                .setUserId(String.valueOf(USER))
                .setIntent("CLONE_URL")
                .setStatus("RUNNING")
                .setReferenceType("URL")
                .setReferenceRef(SANITIZED_URL)
                .setRequestSummaryJson("{\"tenantId\":\"tenant-a\",\"url\":\"" + SANITIZED_URL + "\"}")
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now())
                .setDelFlag(0);
        repo.insert(remote);
        StudioAiGeneration imageRun = new StudioAiGeneration()
                .setRunId("run-image-1")
                .setUserId(String.valueOf(USER))
                .setIntent("CLONE_IMAGE")
                .setStatus("SUCCEEDED")
                .setRequestSummaryJson("{\"tenantId\":\"tenant-a\"}")
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now())
                .setDelFlag(0);
        repo.insert(imageRun);

        // 跨租户：按不存在处理（查询/取消均不可见）
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.getRun("tenant-b", "run-remote-1")).code());
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.cancel("tenant-b", "run-remote-1")).code());
        // 非 URL intent：按不存在处理
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.getRun(TENANT, "run-image-1")).code());
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.cancel(TENANT, "run-image-1")).code());
        assertEquals(UrlConstants.ERR_RUN_NOT_FOUND,
                assertThrows(UrlException.class, () -> service.getRun(TENANT, "no-such-run")).code());

        // 本租户但不在本地活动任务中：标记记录 CANCELLED
        Map<String, Object> cancelView = service.cancel(TENANT, "run-remote-1");
        assertEquals(Boolean.FALSE, cancelView.get("cancelled"));
        assertEquals("CANCELLED", cancelView.get("status"));
        StudioAiGeneration updated = repo.selectByRunId("run-remote-1");
        assertEquals("CANCELLED", updated.getStatus());
        assertEquals(UrlConstants.ERR_CANCELLED, updated.getErrorCode());
        assertTrue(updated.getResultSummaryJson().contains("cancelled"));

        // 再次取消：已结束无需取消，状态保持
        Map<String, Object> again = service.cancel(TENANT, "run-remote-1");
        assertEquals(Boolean.FALSE, again.get("cancelled"));
        assertEquals("CANCELLED", again.get("status"));

        // 租户隔离的 GET run：跨租户不可读，本租户可读
        Map<String, Object> view = service.getRun(TENANT, "run-remote-1");
        assertEquals("run-remote-1", view.get("runId"));
        assertEquals("CANCELLED", view.get("status"));
    }

    @Test
    void concurrencyLimitReturnsBusyWithoutBlockingOtherRuns() throws Exception {
        urlSettings.setMaxConcurrentCaptures(1);
        service = buildService();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        capturePort.handler((request, handle) -> {
            started.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) {
                    Thread.currentThread().interrupt();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return UrlTestSupport.sampleCapture(false);
        });
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<UrlRunResult> first = pool.submit(() -> service.run(new UrlRunCommand(
                    TENANT, USER, false, null, null, SANITIZED_URL, null, false, false, null, null, null)));
            assertTrue(started.await(10, TimeUnit.SECONDS), "首个抓取应占用并发槽位");

            UrlException busy = assertThrows(UrlException.class, () -> service.run(new UrlRunCommand(
                    TENANT, 1002L, false, null, null, SANITIZED_URL, null, false, false, null, null, null)));
            assertEquals(UrlConstants.ERR_BUSY, busy.code());
            assertTrue(busy.retryable());
            assertTrue(repo.selectListByCondition(null, null, "FAILED", 10).stream()
                    .anyMatch(r -> UrlConstants.ERR_BUSY.equals(r.getErrorCode())), "超限请求应记录 FAILED/URL_BUSY run");

            release.countDown();
            assertEquals("SUCCEEDED", first.get(15, TimeUnit.SECONDS).status());

            // 槽位释放后可继续运行
            assertEquals("SUCCEEDED", service.run(new UrlRunCommand(
                    TENANT, 1003L, false, null, null, SANITIZED_URL, null, false, false, null, null, null)).status());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void cloneWithPageIdCreatesStandardDraftAndReusablePreviewToken() {
        vlm.enqueueText(VLM_SUCCESS_JSON);
        StudioAiDraftApplicationService draftService = mock(StudioAiDraftApplicationService.class);
        when(draftService.createDraft(anyString(), anyLong(), anyBoolean(), anyLong(), anyString(),
                any(AiGenerationRequest.class), any(AiGenerationResult.class)))
                .thenReturn(new StudioAiDraft().setId(5566L));
        service.setDraftApplicationService(draftService);
        UrlRunCommand command = new UrlRunCommand(TENANT, USER, false, 77L, 88L, URL_WITH_SECRET,
                null, false, false, null, null, null);

        UrlRunResult result = service.run(command);

        assertEquals("SUCCEEDED", result.status());
        assertEquals("5566", result.draftId());
        assertNull(result.draftError());
        assertNotNull(result.previewToken());
        assertTrue(previewService.serveReusable(result.previewToken()).found());
        assertTrue(previewService.serveReusable(result.previewToken()).found(), "并排预览 token 可重复读取");
        assertFalse(result.toMap().containsKey("previewToken"), "previewToken 不得进入 run 摘要");
        assertEquals("5566", result.toMap().get("draftId"));

        ArgumentCaptor<AiGenerationRequest> requestCaptor = ArgumentCaptor.forClass(AiGenerationRequest.class);
        ArgumentCaptor<AiGenerationResult> resultCaptor = ArgumentCaptor.forClass(AiGenerationResult.class);
        verify(draftService).createDraft(eq(TENANT), eq(USER), eq(false), eq(88L), anyString(),
                requestCaptor.capture(), resultCaptor.capture());
        assertEquals("URL 复刻：" + SANITIZED_URL, requestCaptor.getValue().prompt());
        assertEquals(result.nodes(), resultCaptor.getValue().nodes());
        StudioAiGeneration run = repo.selectByRunId(result.runId());
        assertNotNull(run);
        assertEquals(5566L, run.getDraftId());
    }

    private String awaitRunId() throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < deadline) {
            List<String> ids = repo.runIds();
            if (!ids.isEmpty()) {
                return ids.get(0);
            }
            Thread.sleep(20L);
        }
        throw new AssertionError("未等到 run 记录插入");
    }
}
