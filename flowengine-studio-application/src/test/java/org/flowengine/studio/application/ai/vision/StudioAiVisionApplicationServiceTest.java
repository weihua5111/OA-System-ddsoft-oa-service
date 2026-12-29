package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.validation.StudioAiOutputValidator;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.application.ai.vision.diff.VisionDiffLoop;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewHtmlBuilder;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewTokenStore;
import org.flowengine.studio.application.ai.vision.render.Java2DPreviewRenderer;
import org.flowengine.studio.application.ai.vision.render.PlaywrightDraftRenderer;
import org.flowengine.studio.application.ai.vision.run.StudioAiVisionApplicationService;
import org.flowengine.studio.application.ai.vision.run.VisionRunCommand;
import org.flowengine.studio.application.ai.vision.run.VisionRunResult;
import org.flowengine.studio.application.ai.vision.sir.VisionSirPipeline;
import org.flowengine.studio.application.ai.vision.upload.HeuristicVirusScanner;
import org.flowengine.studio.application.ai.vision.upload.LocalVisionAssetStorage;
import org.flowengine.studio.application.ai.vision.upload.VisionPolicyService;
import org.flowengine.studio.application.ai.vision.upload.VisionUploadService;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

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
 * STUDIO-AI-21 端到端编排验收（不依赖 Spring/数据库/真实外网）：
 * 受管资产 → SIR → Catalog 映射 → AI-11/Strict 编译 → Java2D 降级预览 + SSIM 定点 patch（≤3 轮）→
 * 多视口检查 → 保真度指标 → run 记录（CLONE_IMAGE / referenceRef=assetId / fidelityJson / 无 base64）。
 */
@Tag("local")
class StudioAiVisionApplicationServiceTest {

    private static final String TENANT = "tenant-a";
    private static final Long USER = 1001L;

    @TempDir
    Path tempDir;

    private VisionSettings settings;
    private VisionTestSupport.FakeVlmPort vlm;
    private VisionTestSupport.InMemoryGenerationRepository generationRepository;
    private VisionUploadService uploadService;
    private DraftPreviewService previewService;
    private StudioAiVisionApplicationService service;

    @BeforeEach
    void setUp() {
        settings = VisionTestSupport.defaultSettings(tempDir);
        VisionTestSupport.InMemoryVisionAssetRepository assetRepository =
                new VisionTestSupport.InMemoryVisionAssetRepository();
        LocalVisionAssetStorage storage = new LocalVisionAssetStorage(settings);
        uploadService = new VisionUploadService(new VisionPolicyService(settings), assetRepository, storage,
                new HeuristicVirusScanner(), settings);
        vlm = new VisionTestSupport.FakeVlmPort();
        VisionSirPipeline pipeline = new VisionSirPipeline(vlm, VisionTestSupport.FakeOcrPort.degraded(), settings);
        DraftPreviewTokenStore tokenStore = new DraftPreviewTokenStore();
        previewService = new DraftPreviewService(tokenStore, new DraftPreviewHtmlBuilder(),
                new PlaywrightDraftRenderer(settings), new Java2DPreviewRenderer(), settings);
        generationRepository = new VisionTestSupport.InMemoryGenerationRepository();
        service = new StudioAiVisionApplicationService(
                uploadService,
                new VisionPolicyService(settings),
                pipeline,
                vlm,
                new SirCatalogMapper(),
                new VisionDocumentCompiler(new StrictGenerationValidatorAdapter(), StudioAiOutputValidator.defaultValidator()),
                settings,
                new VisionDiffLoop(),
                previewService,
                new VisionFidelityEvaluator());
        service.setGenerationRepository(generationRepository);
    }

    private StudioVisionAsset uploadSample(byte[] image) {
        return uploadService.upload(new VisionUploadService.UploadCommand(
                TENANT, USER, false, null, "sample.png", image, true)).asset();
    }

    @Test
    void fullCloneRunPersistsFidelityAndNeverStoresBase64() {
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(1440, 900));
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", "line", "月度销售趋势"));
        VisionFidelityEvaluator.ExpectedSpec expected = new VisionFidelityEvaluator.ExpectedSpec(
                "sample-full", "prototype",
                List.of("page-shell", "heading", "btn", "data-table", "chart(line)"),
                List.of("销售数据仪表盘", "查询", "订单列表", "月度销售趋势"),
                List.of("line"));
        VisionRunCommand command = new VisionRunCommand(TENANT, USER, false, null, null,
                asset.getId(), "生成销售仪表盘", true, true, expected, "sess-1", null);

        VisionRunResult result = service.run(command);

        assertEquals("SUCCEEDED", result.status());
        assertEquals(String.valueOf(asset.getId()), result.assetId());
        assertNotNull(result.modelKey());
        assertTrue(result.modelKey().contains("deepseek-v4.1-flash-1214"), "run 记录必须写入实际模型: " + result.modelKey());
        assertNotNull(result.sir());
        assertNotNull(result.mapping());
        assertFalse(result.nodes().isEmpty());
        assertNotNull(result.compiledDocument());
        assertEquals(0, result.compileRepairRounds());
        assertNotNull(result.diffOutcome());
        assertTrue(result.diffOutcome().rounds() >= 0 && result.diffOutcome().rounds() <= 3,
                "diff 轮次必须 ≤3");
        assertNotNull(result.diffOutcome().lastRender());
        assertEquals("java2d-fallback", result.diffOutcome().lastRender().method());
        assertTrue(result.diffOutcome().lastRender().ok());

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

        VisionFidelityEvaluator.FidelityReport fidelity = result.fidelity();
        assertNotNull(fidelity);
        assertEquals(1.0, fidelity.componentMappingCoverage(), 0.0001);
        assertEquals(5, fidelity.expectedComponentCount());
        assertEquals(5, fidelity.expectedComponentMatched());
        assertEquals(1.0, fidelity.sirMappingCoverage(), 0.0001);
        assertEquals(1.0, fidelity.textAccuracy(), 0.0001);
        assertEquals(1.0, fidelity.chartRecognition(), 0.0001);
        assertTrue(fidelity.blockStructureConsistency() > 0.3);
        assertNotNull(fidelity.ssim());
        assertTrue(fidelity.ssim() >= 0 && fidelity.ssim() <= 1);
        assertNotNull(result.fidelityJudge());
        assertNotNull(result.perceptionSummary());
        assertEquals(Boolean.TRUE, result.perceptionSummary().get("ocrDegraded"));

        // run 记录：intent=CLONE_IMAGE, referenceRef=assetId, modelKey 实际模型, fidelityJson 指标, 无原图 base64
        StudioAiGeneration run = generationRepository.selectByRunId(result.runId());
        assertNotNull(run);
        assertEquals("SUCCEEDED", run.getStatus());
        assertEquals("CLONE_IMAGE", run.getIntent());
        assertEquals("IMAGE", run.getReferenceType());
        assertEquals(String.valueOf(asset.getId()), run.getReferenceRef());
        assertTrue(run.getModelKey().contains("deepseek-v4.1-flash-1214"));
        assertNotNull(run.getFidelityJson());
        assertTrue(run.getFidelityJson().contains("componentMappingCoverage"));
        assertTrue(run.getFidelityJson().contains("ssim"));
        assertTrue(run.getFidelityJson().contains("converged"));
        assertNotNull(run.getRequestSummaryJson());
        assertTrue(run.getRequestSummaryJson().contains(asset.getSha256()));
        assertNotNull(run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("diff"));
        for (String json : List.of(run.getFidelityJson(), run.getRequestSummaryJson(), run.getResultSummaryJson(),
                result.toMap().toString())) {
            assertFalse(json.contains("data:image"), "摘要不得包含原图 data URL");
            assertFalse(json.contains("base64"), "摘要不得包含 base64 字段");
            assertFalse(json.contains("iVBOR"), "摘要不得包含 PNG base64 片段");
        }
        assertTrue(run.getLatencyMs() != null && run.getLatencyMs() >= 0);
        assertEquals(120, run.getPromptTokens(), "run 记录应累计模型 promptTokens");

        // GET run 摘要可读回（显式租户与归属校验）
        Map<String, Object> runView = service.getRunOwned(TENANT, USER, false, result.runId());
        assertEquals("SUCCEEDED", runView.get("status"));
        assertEquals("CLONE_IMAGE", runView.get("intent"));
        assertNotNull(runView.get("fidelity"));
    }

    @Test
    void unrecoverableTruncationMarksRunFailedWithErrorCode() {
        settings.setChunkHeight(1800);
        settings.setChunkMinHeight(1000);
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(1440, 900));
        vlm.enqueue("{\"sections\":[", "length");
        vlm.enqueue("{\"sections\":[", "length");
        VisionRunCommand command = new VisionRunCommand(TENANT, USER, false, null, null,
                asset.getId(), null, true, false, null, null, null);

        VisionException error = assertThrows(VisionException.class, () -> service.run(command));

        assertEquals(VisionConstants.ERR_SIR_TRUNCATED, error.code());
        List<StudioAiGeneration> runs = generationRepository.selectListByCondition(null, null, null, 10);
        assertEquals(1, runs.size());
        StudioAiGeneration run = runs.get(0);
        assertEquals("FAILED", run.getStatus());
        assertEquals(VisionConstants.ERR_SIR_TRUNCATED, run.getErrorCode());
        assertEquals("CLONE_IMAGE", run.getIntent());
        assertEquals(String.valueOf(asset.getId()), run.getReferenceRef());
        assertTrue(run.getFidelityJson() == null, "失败 run 不写 fidelity 指标");
    }

    @Test
    void disabledTenantRejectedBeforeAnyRunRecord() {
        settings.setDisabledTenants("tenant-blocked");
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(320, 200));
        VisionRunCommand command = new VisionRunCommand("tenant-blocked", USER, false, null, null,
                asset.getId(), null, true, false, null, null, null);

        VisionException error = assertThrows(VisionException.class, () -> service.run(command));
        assertEquals(VisionConstants.ERR_TENANT_DISABLED, error.code());
        assertTrue(generationRepository.operations.isEmpty(), "租户关闭时不得创建 run 记录");
    }

    @Test
    void runDetailEnforcesTenantIntentAndOwnership() {
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(320, 200));
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", "line", "月度销售趋势"));
        VisionRunCommand command = new VisionRunCommand(TENANT, USER, false, null, null,
                asset.getId(), null, true, false, null, null, null);
        VisionRunResult result = service.run(command);

        // 本人可读
        assertEquals("SUCCEEDED", service.getRunOwned(TENANT, USER, false, result.runId()).get("status"));
        // 同租户非本人：按不存在处理
        assertEquals(VisionConstants.ERR_RUN_NOT_FOUND,
                assertThrows(VisionException.class,
                        () -> service.getRunOwned(TENANT, 2002L, false, result.runId())).code());
        // 同租户管理员可读
        assertEquals("SUCCEEDED", service.getRunOwned(TENANT, 2002L, true, result.runId()).get("status"));
        // 跨租户（含管理员）：按不存在处理
        assertEquals(VisionConstants.ERR_RUN_NOT_FOUND,
                assertThrows(VisionException.class,
                        () -> service.getRunOwned("tenant-b", USER, false, result.runId())).code());
        assertEquals(VisionConstants.ERR_RUN_NOT_FOUND,
                assertThrows(VisionException.class,
                        () -> service.getRunOwned("tenant-b", 2002L, true, result.runId())).code());
        // 非 CLONE_IMAGE intent：按不存在处理
        StudioAiGeneration urlRun = new StudioAiGeneration()
                .setRunId("run-url-1")
                .setUserId(String.valueOf(USER))
                .setCreatedBy(String.valueOf(USER))
                .setIntent("CLONE_URL")
                .setStatus("SUCCEEDED")
                .setRequestSummaryJson("{\"tenantId\":\"" + TENANT + "\"}")
                .setCreateTime(java.time.LocalDateTime.now())
                .setUpdateTime(java.time.LocalDateTime.now())
                .setDelFlag(0);
        generationRepository.insert(urlRun);
        assertEquals(VisionConstants.ERR_RUN_NOT_FOUND,
                assertThrows(VisionException.class,
                        () -> service.getRunOwned(TENANT, USER, true, "run-url-1")).code());
        // 缺少身份/空 runId：参数错误
        assertEquals(VisionConstants.ERR_BAD_REQUEST,
                assertThrows(VisionException.class,
                        () -> service.getRunOwned(TENANT, null, false, result.runId())).code());
        assertEquals(VisionConstants.ERR_BAD_REQUEST,
                assertThrows(VisionException.class,
                        () -> service.getRunOwned(TENANT, USER, false, " ")).code());
    }

    @Test
    void crossTenantAssetRejected() {
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(320, 200));
        VisionRunCommand command = new VisionRunCommand("tenant-b", USER, false, null, null,
                asset.getId(), null, true, false, null, null, null);

        VisionException error = assertThrows(VisionException.class, () -> service.run(command));
        assertEquals(VisionConstants.ERR_ASSET_NOT_FOUND, error.code());
        assertTrue(generationRepository.operations.isEmpty());
    }

    @Test
    void cloneWithPageIdCreatesStandardDraftAndReusablePreviewToken() {
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(1440, 900));
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", "line", "月度销售趋势"));
        StudioAiDraftApplicationService draftService = mock(StudioAiDraftApplicationService.class);
        when(draftService.createDraft(anyString(), anyLong(), anyBoolean(), anyLong(), anyString(),
                any(AiGenerationRequest.class), any(AiGenerationResult.class)))
                .thenReturn(new StudioAiDraft().setId(4321L));
        service.setDraftApplicationService(draftService);
        VisionRunCommand command = new VisionRunCommand(TENANT, USER, false, 77L, 88L,
                asset.getId(), "生成销售仪表盘", true, false, null, "sess-1", null);

        VisionRunResult result = service.run(command);

        assertEquals("SUCCEEDED", result.status());
        assertEquals("4321", result.draftId());
        assertNull(result.draftError());
        assertNotNull(result.previewToken());
        assertTrue(previewService.serveReusable(result.previewToken()).found(),
                "并排预览 token 应可重复读取");
        assertTrue(previewService.serveReusable(result.previewToken()).found());
        assertFalse(result.toMap().containsKey("previewToken"), "previewToken 不得进入摘要");
        assertEquals("4321", result.toMap().get("draftId"));

        ArgumentCaptor<AiGenerationRequest> requestCaptor = ArgumentCaptor.forClass(AiGenerationRequest.class);
        ArgumentCaptor<AiGenerationResult> resultCaptor = ArgumentCaptor.forClass(AiGenerationResult.class);
        verify(draftService).createDraft(eq(TENANT), eq(USER), eq(false), eq(88L), anyString(),
                requestCaptor.capture(), resultCaptor.capture());
        assertEquals("生成销售仪表盘", requestCaptor.getValue().prompt());
        assertEquals(result.nodes(), resultCaptor.getValue().nodes());
        StudioAiGeneration run = generationRepository.selectByRunId(result.runId());
        assertNotNull(run);
        assertEquals(4321L, run.getDraftId());
    }

    @Test
    void cloneReportsDraftErrorWithoutFailingRunWhenDraftCreationFails() {
        StudioVisionAsset asset = uploadSample(VisionTestSupport.png(1440, 900));
        vlm.enqueueText(VisionTestSupport.sirJsonTextOnly("销售数据仪表盘", "line", "月度销售趋势"));
        StudioAiDraftApplicationService draftService = mock(StudioAiDraftApplicationService.class);
        when(draftService.createDraft(anyString(), anyLong(), anyBoolean(), anyLong(), anyString(),
                any(AiGenerationRequest.class), any(AiGenerationResult.class)))
                .thenThrow(new RuntimeException("页面不存在或无权访问"));
        service.setDraftApplicationService(draftService);
        VisionRunCommand command = new VisionRunCommand(TENANT, USER, false, 77L, 88L,
                asset.getId(), null, true, false, null, null, null);

        VisionRunResult result = service.run(command);

        assertEquals("SUCCEEDED", result.status());
        assertNull(result.draftId(), "草稿失败不得伪造 draftId");
        assertNotNull(result.draftError());
        assertTrue(result.draftError().contains("页面不存在或无权访问"));
        assertNotNull(result.previewToken(), "草稿失败仍应返回可用的并排预览 token");
        assertTrue(previewService.serveReusable(result.previewToken()).found());
    }
}
