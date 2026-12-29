package org.flowengine.studio.api;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewHtmlBuilder;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewTokenStore;
import org.flowengine.studio.application.ai.vision.render.Java2DPreviewRenderer;
import org.flowengine.studio.application.ai.vision.render.PlaywrightDraftRenderer;
import org.flowengine.studio.application.ai.vision.render.VisionViewport;
import org.flowengine.studio.application.ai.vision.run.StudioAiVisionApplicationService;
import org.flowengine.studio.application.ai.vision.run.VisionRunCommand;
import org.flowengine.studio.application.ai.vision.run.VisionRunResult;
import org.flowengine.studio.application.ai.vision.upload.HeuristicVirusScanner;
import org.flowengine.studio.application.ai.vision.upload.LocalVisionAssetStorage;
import org.flowengine.studio.application.ai.vision.upload.VisionPolicyService;
import org.flowengine.studio.application.ai.vision.upload.VisionUploadService;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.flowengine.studio.domain.ai.vision.StudioVisionAssetRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * STUDIO-AI-21 API 验收（MockMvc standalone）：
 * 配置返回告知与上限、上传/粘贴的告知确认与错误码映射、受管资产查询租户隔离、
 * clone/run 委派与参数透传、一次性 token 预览页 200→404。
 */
@Tag("local")
class StudioAiVisionControllerTest {

    private static final String TENANT = "t1";
    private static final String USER_ID = "1001";

    @TempDir
    Path tempDir;

    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private VisionSettings settings;
    private VisionUploadService uploadService;
    private StudioAiVisionApplicationService visionService;
    private StudioAiVisionController controller;
    private MockMvc mockMvc;
    private DraftPreviewService previewService;
    private MockMvc previewMvc;
    private InMemoryAssetRepository assetRepository;

    @BeforeEach
    void setUp() {
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getUserIdStr).thenReturn(USER_ID);
        login.when(LoginHelper::isAdmin).thenReturn(false);

        settings = new VisionSettings();
        settings.setStorageDir(tempDir.resolve("assets").toString());
        settings.setPreviewBaseUrl("http://127.0.0.1:8083");
        settings.setPlaywrightScript(tempDir.resolve("no-script.mjs").toString());
        settings.setPreviewTokenTtlMs(60_000L);
        assetRepository = new InMemoryAssetRepository();
        uploadService = new VisionUploadService(new VisionPolicyService(settings), assetRepository,
                new LocalVisionAssetStorage(settings), new HeuristicVirusScanner(), settings);
        visionService = mock(StudioAiVisionApplicationService.class);
        controller = new StudioAiVisionController(new VisionPolicyService(settings), uploadService, visionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new StudioAiVisionExceptionHandler())
                .build();

        DraftPreviewTokenStore tokenStore = new DraftPreviewTokenStore();
        previewService = new DraftPreviewService(tokenStore, new DraftPreviewHtmlBuilder(),
                new PlaywrightDraftRenderer(settings), new Java2DPreviewRenderer(), settings);
        previewMvc = MockMvcBuilders.standaloneSetup(new StudioAiVisionPreviewController(previewService))
                .setControllerAdvice(new StudioAiVisionExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
    }

    private static byte[] png(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
        } finally {
            g.dispose();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void configExposesPolicyAndLimits() throws Exception {
        mockMvc.perform(get("/studio/ai/vision/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.noticeRequired").value(true))
                .andExpect(jsonPath("$.data.maxBytes").value(10485760))
                .andExpect(jsonPath("$.data.rejectedFormats[0]").value("SVG"));
    }

    @Test
    void uploadWithoutNoticeAcknowledgementReturnsStableErrorCode() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.png", "image/png", png(64, 48));
        mockMvc.perform(multipart("/studio/ai/vision/upload").file(file)
                        .param("noticeAcknowledged", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.errorCode").value("VISION_NOTICE_REQUIRED"));
    }

    @Test
    void uploadAcceptsPngAndReturnsManagedAssetViewWithoutBase64() throws Exception {
        byte[] image = png(64, 48);
        MockMultipartFile file = new MockMultipartFile("file", "sample.png", "image/png", image);
        MvcResult result = mockMvc.perform(multipart("/studio/ai/vision/upload").file(file)
                        .param("noticeAcknowledged", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.asset.format").value("PNG"))
                .andExpect(jsonPath("$.data.asset.width").value(64))
                .andExpect(jsonPath("$.data.asset.height").value(48))
                .andExpect(jsonPath("$.data.requestSummary.reused").value(false))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("base64"), "上传响应不得包含原图 base64");
        assertFalse(body.contains("data:image"));
        assertFalse(body.contains(Base64.getEncoder().encodeToString(image).substring(0, 24)),
                "上传响应不得回显原图数据");
    }

    @Test
    void pasteRejectsSvgAndAcceptsDataUrlPng() throws Exception {
        String svg = Base64.getEncoder().encodeToString("<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>"
                .getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(post("/studio/ai/vision/upload/paste")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageBase64\":\"" + svg + "\",\"fileName\":\"x.svg\","
                                + "\"noticeAcknowledged\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.errorCode").value("VISION_SVG_REJECTED"));

        String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(png(32, 24));
        mockMvc.perform(post("/studio/ai/vision/upload/paste")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageBase64\":\"" + dataUrl + "\",\"fileName\":\"pasted.png\","
                                + "\"noticeAcknowledged\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.asset.format").value("PNG"))
                .andExpect(jsonPath("$.data.asset.width").value(32));
    }

    @Test
    void assetQueryIsTenantIsolated() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.png", "image/png", png(20, 20));
        MvcResult upload = mockMvc.perform(multipart("/studio/ai/vision/upload").file(file)
                        .param("noticeAcknowledged", "true"))
                .andExpect(status().isOk())
                .andReturn();
        String body = upload.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String assetId = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readTree(body).path("data").path("asset").path("assetId").asText();
        assertFalse(assetId.isBlank());

        mockMvc.perform(get("/studio/ai/vision/assets/" + assetId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.assetId").value(assetId));

        tenant.when(TenantHelper::getTenantId).thenReturn("t2");
        mockMvc.perform(get("/studio/ai/vision/assets/" + assetId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.errorCode").value("VISION_ASSET_NOT_FOUND"));
    }

    @Test
    void cloneDelegatesCommandAndReturnsRunSummary() throws Exception {
        VisionRunResult result = new VisionRunResult("run-1", "SUCCEEDED", "1001",
                "vision-primary:deepseek-v4.1-flash-1214", "vision-primary", "deepseek-v4.1-flash-1214",
                null, null, List.of(), null, 0, false, null, null, null, null,
                Map.of("vlmCalls", 1), Map.of("latencyMs", 10), 10L);
        when(visionService.run(any(VisionRunCommand.class))).thenReturn(result);

        mockMvc.perform(post("/studio/ai/vision/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetId\":\"1001\",\"instruction\":\"生成登录页\",\"projectId\":\"77\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.runId").value("run-1"))
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"));

        ArgumentCaptor<VisionRunCommand> captor = ArgumentCaptor.forClass(VisionRunCommand.class);
        verify(visionService).run(captor.capture());
        VisionRunCommand command = captor.getValue();
        assertEquals(TENANT, command.tenantId());
        assertEquals(1001L, command.userId());
        assertEquals(1001L, command.assetId());
        assertEquals("生成登录页", command.instruction());
        assertEquals(77L, command.projectId());
        assertTrue(command.generatePreview());
        assertTrue(command.multiViewport());
    }

    @Test
    void cloneResponseExposesSirDocumentDraftIdAndPreviewTokenButNotInSummary() throws Exception {
        org.flowengine.studio.application.ai.vision.sir.SirDocument sir =
                new org.flowengine.studio.application.ai.vision.sir.SirDocument()
                        .setPage(new org.flowengine.studio.application.ai.vision.sir.SirDocument.Page()
                                .setTitle("复刻仪表盘").setArchetype("dashboard"));
        VisionRunResult result = new VisionRunResult("run-2", "SUCCEEDED", "1001",
                "vision-primary:deepseek-v4.1-flash-1214", "vision-primary", "deepseek-v4.1-flash-1214",
                sir, null, List.of(), null, 0, false, null, null, null, null,
                Map.of("vlmCalls", 1), Map.of("latencyMs", 10), 10L,
                "9001", "ui-preview-token-abc", null);
        when(visionService.run(any(VisionRunCommand.class))).thenReturn(result);

        mockMvc.perform(post("/studio/ai/vision/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetId\":\"1001\",\"projectId\":\"77\",\"pageId\":\"88\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.draftId").value("9001"))
                .andExpect(jsonPath("$.data.previewToken").value("ui-preview-token-abc"))
                .andExpect(jsonPath("$.data.sir.page.title").value("复刻仪表盘"))
                .andExpect(jsonPath("$.data.sir.page.archetype").value("dashboard"));

        assertFalse(result.toMap().containsKey("previewToken"), "previewToken 不得进入 run 摘要");
        assertEquals("9001", result.toMap().get("draftId"), "draftId 可进入 run 摘要用于追溯");
    }

    @Test
    void reusablePreviewTokenIsReadableMoreThanOnceThroughPreviewController() throws Exception {
        DraftPreviewService.PreviewSession session = previewService.publishForUi(
                TENANT, List.of(), VisionViewport.desktop());
        for (int i = 0; i < 2; i++) {
            MvcResult result = previewMvc.perform(get("/studio/ai/vision/preview/" + session.token()))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                    .andReturn();
            String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertTrue(html.contains("Studio Draft Preview"));
            assertNotNull(result.getResponse().getHeader("Content-Security-Policy"));
            assertTrue(result.getResponse().getHeader("Content-Security-Policy").contains("script-src 'none'"));
        }
        previewService.revoke(session.token());
        previewMvc.perform(get("/studio/ai/vision/preview/" + session.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void getRunDelegatesToApplicationService() throws Exception {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("runId", "run-1");
        view.put("status", "SUCCEEDED");
        view.put("fidelity", Map.of("componentMappingCoverage", 1.0, "ssim", 0.83));
        when(visionService.getRunOwned(TENANT, 1001L, false, "run-1")).thenReturn(view);

        mockMvc.perform(get("/studio/ai/vision/runs/run-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.runId").value("run-1"))
                .andExpect(jsonPath("$.data.fidelity.ssim").value(0.83));
        verify(visionService).getRunOwned(TENANT, 1001L, false, "run-1");
    }

    @Test
    void previewPageIsOneTimeHtml() throws Exception {
        DraftPreviewService.PreviewSession session = previewService.publish(TENANT, List.of(),
                VisionViewport.desktop());
        MvcResult first = previewMvc.perform(get("/studio/ai/vision/preview/" + session.token()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn();
        String html = first.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("Studio Draft Preview"));
        assertNotNull(first.getResponse().getHeader("Content-Security-Policy"));
        assertTrue(first.getResponse().getHeader("Content-Security-Policy").contains("script-src 'none'"));

        previewMvc.perform(get("/studio/ai/vision/preview/" + session.token()))
                .andExpect(status().isNotFound());
    }

    /** 内存受管资产仓储（与 MyBatis 实现相同租户隔离语义）。 */
    private static class InMemoryAssetRepository implements StudioVisionAssetRepository {
        private final AtomicLong ids = new AtomicLong(2000);
        private final Map<Long, StudioVisionAsset> byId = new LinkedHashMap<>();

        @Override
        public int insert(StudioVisionAsset asset) {
            if (asset.getId() == null) {
                asset.setId(ids.incrementAndGet());
            }
            byId.put(asset.getId(), asset);
            return 1;
        }

        @Override
        public StudioVisionAsset selectByIdAndTenant(Long id, String tenantId) {
            StudioVisionAsset asset = id == null ? null : byId.get(id);
            return asset != null && String.valueOf(asset.getTenantId()).equals(tenantId) ? asset : null;
        }

        @Override
        public StudioVisionAsset selectBySha256(String tenantId, String sha256) {
            return byId.values().stream()
                    .filter(a -> String.valueOf(a.getTenantId()).equals(tenantId)
                            && String.valueOf(a.getSha256()).equals(sha256))
                    .findFirst().orElse(null);
        }
    }
}
