package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.url.StudioAiUrlApplicationService;
import org.flowengine.studio.application.ai.url.UrlConstants;
import org.flowengine.studio.application.ai.url.UrlException;
import org.flowengine.studio.application.ai.url.UrlPolicyService;
import org.flowengine.studio.application.ai.url.UrlRunCommand;
import org.flowengine.studio.application.ai.url.UrlRunResult;
import org.flowengine.studio.application.ai.url.UrlSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * STUDIO-AI-22 API 验收（MockMvc standalone）：
 * 配置返回安全策略与上限（不回显内网白名单）、clone 委派与参数透传、错误码统一映射（data.errorCode + retryable）、
 * run 查询/取消委派与租户上下文提取、控制器登录校验注解与既有端点不被改动。
 */
@Tag("local")
class StudioAiUrlControllerTest {

    private static final String TENANT = "t1";
    private static final String USER_ID = "1001";

    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private UrlSettings settings;
    private StudioAiUrlApplicationService urlService;
    private StudioAiUrlController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getUserIdStr).thenReturn(USER_ID);
        login.when(LoginHelper::isAdmin).thenReturn(false);

        settings = new UrlSettings();
        urlService = mock(StudioAiUrlApplicationService.class);
        controller = new StudioAiUrlController(new UrlPolicyService(settings), urlService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new StudioAiUrlExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
    }

    private static UrlRunResult stubResult() {
        return new UrlRunResult(
                "run-1", "SUCCEEDED", "https://example.com/fixture", "https://example.com/fixture",
                "vision-primary-deepseek-v4.1-flash-1214:deepseek-v4.1-flash-1214",
                "vision-primary-deepseek-v4.1-flash-1214", "deepseek-v4.1-flash-1214",
                UrlConstants.MODE_DOM_PLUS_VLM, false,
                null, null, List.of(), null, 0, false, null, null, null,
                Map.of("allPass", true),
                Map.of("dom", Map.of("interactiveMappingCoverage", 1.0)),
                Map.of("latencyMs", 12),
                12L);
    }

    @Test
    void configExposesPolicyLimitsAndNoticeWithoutInternalHosts() throws Exception {
        settings.setInternalAllowlist("secret-internal.corp");
        MvcResult result = mockMvc.perform(get("/studio/ai/url/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.tenantId").value(TENANT))
                .andExpect(jsonPath("$.data.allowedSchemes[0]").value("http"))
                .andExpect(jsonPath("$.data.allowedSchemes[1]").value("https"))
                .andExpect(jsonPath("$.data.readOnly").value(true))
                .andExpect(jsonPath("$.data.methodsAllowed[0]").value("GET"))
                .andExpect(jsonPath("$.data.noCredentialFill").value(true))
                .andExpect(jsonPath("$.data.noExternalHotlink").value(true))
                .andExpect(jsonPath("$.data.externalAssetPolicy").value(UrlConstants.EXTERNAL_ASSET_PLACEHOLDER))
                .andExpect(jsonPath("$.data.maxRedirects").value(5))
                .andExpect(jsonPath("$.data.timeoutMs").value(30000))
                .andExpect(jsonPath("$.data.robotsRespected").value(true))
                .andExpect(jsonPath("$.data.viewports[0]").value(1440))
                .andExpect(jsonPath("$.data.viewports[2]").value(390))
                .andExpect(jsonPath("$.data.internalAllowlistConfigured").value(true))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("secret-internal.corp"), "配置视图不得回显内网白名单主机名");
        assertTrue(body.contains("DOM_ONLY"));
        assertTrue(body.contains("DOM_PLUS_VLM"));
        assertTrue(body.contains("URL_AUTH_REQUIRED"));
    }

    @Test
    void cloneDelegatesCommandAndReturnsRunSummary() throws Exception {
        when(urlService.run(any(UrlRunCommand.class))).thenReturn(stubResult());

        MvcResult result = mockMvc.perform(post("/studio/ai/url/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/fixture?token=secret\",\"instruction\":\"复刻登录页\","
                                + "\"projectId\":\"77\",\"pageId\":\"88\",\"sessionId\":\"s-1\",\"workaiRunId\":\"w-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.runId").value("run-1"))
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.data.mode").value(UrlConstants.MODE_DOM_PLUS_VLM))
                .andExpect(jsonPath("$.data.degraded").value(false))
                .andExpect(jsonPath("$.data.fidelityJudge.allPass").value(true))
                .andReturn();

        ArgumentCaptor<UrlRunCommand> captor = ArgumentCaptor.forClass(UrlRunCommand.class);
        verify(urlService).run(captor.capture());
        UrlRunCommand command = captor.getValue();
        assertEquals(TENANT, command.tenantId());
        assertEquals(1001L, command.userId());
        assertFalse(command.admin());
        assertEquals(77L, command.projectId());
        assertEquals(88L, command.pageId());
        assertEquals("https://example.com/fixture?token=secret", command.url());
        assertEquals("复刻登录页", command.instruction());
        assertTrue(command.generatePreview(), "未显式指定时默认渲染预览");
        assertTrue(command.multiViewport(), "未显式指定时默认多视口检查");
        assertNull(command.expected(), "HTTP 入口不允许传入评测期望标注");
        assertEquals("s-1", command.sessionId());
        assertEquals("w-1", command.workaiRunId());

        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("token=secret"), "响应摘要不得回显带敏感查询串的原始 URL");
        assertFalse(body.contains("data:image"));
        assertFalse(body.contains("base64"));
    }

    @Test
    void cloneResponseExposesSirDocumentDraftIdAndPreviewTokenButNotInSummary() throws Exception {
        org.flowengine.studio.application.ai.vision.sir.SirDocument sir =
                new org.flowengine.studio.application.ai.vision.sir.SirDocument()
                        .setPage(new org.flowengine.studio.application.ai.vision.sir.SirDocument.Page()
                                .setTitle("URL 复刻页").setArchetype("landing"));
        UrlRunResult result = new UrlRunResult(
                "run-2", "SUCCEEDED", "https://example.com/fixture", "https://example.com/fixture",
                "vision-primary-deepseek-v4.1-flash-1214:deepseek-v4.1-flash-1214",
                "vision-primary-deepseek-v4.1-flash-1214", "deepseek-v4.1-flash-1214",
                UrlConstants.MODE_DOM_PLUS_VLM, false,
                sir, null, List.of(), null, 0, false, null, null, null,
                Map.of("allPass", true), Map.of(), Map.of("latencyMs", 12), 12L,
                "9002", "url-preview-token-xyz", null);
        when(urlService.run(any(UrlRunCommand.class))).thenReturn(result);

        mockMvc.perform(post("/studio/ai/url/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/fixture\",\"projectId\":\"77\",\"pageId\":\"88\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.draftId").value("9002"))
                .andExpect(jsonPath("$.data.previewToken").value("url-preview-token-xyz"))
                .andExpect(jsonPath("$.data.sir.page.title").value("URL 复刻页"))
                .andExpect(jsonPath("$.data.sir.page.archetype").value("landing"));

        assertFalse(result.toMap().containsKey("previewToken"), "previewToken 不得进入 run 摘要");
        assertEquals("9002", result.toMap().get("draftId"), "draftId 可进入 run 摘要用于追溯");
    }

    @Test
    void cloneHonoursExplicitPreviewAndViewportFlags() throws Exception {
        when(urlService.run(any(UrlRunCommand.class))).thenReturn(stubResult());

        mockMvc.perform(post("/studio/ai/url/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/fixture\","
                                + "\"generateDraftPreview\":false,\"multiViewport\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<UrlRunCommand> captor = ArgumentCaptor.forClass(UrlRunCommand.class);
        verify(urlService).run(captor.capture());
        assertFalse(captor.getValue().generatePreview());
        assertFalse(captor.getValue().multiViewport());
        assertNull(captor.getValue().projectId());
        assertNull(captor.getValue().pageId());
    }

    @Test
    void invalidFieldValuesReturnStableErrorEnvelope() throws Exception {
        mockMvc.perform(post("/studio/ai/url/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/\",\"projectId\":\"not-a-number\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.data.errorCode").value(UrlConstants.ERR_BAD_REQUEST))
                .andExpect(jsonPath("$.data.retryable").value(false));
    }

    @Test
    void urlExceptionMapsToStableErrorCodeWithRetryableFlag() throws Exception {
        when(urlService.run(any(UrlRunCommand.class)))
                .thenThrow(new UrlException(UrlConstants.ERR_AUTH_REQUIRED, "目标页面需要登录，请改用上传截图", false));

        mockMvc.perform(post("/studio/ai/url/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/private\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.data.errorCode").value(UrlConstants.ERR_AUTH_REQUIRED))
                .andExpect(jsonPath("$.data.retryable").value(false))
                .andExpect(jsonPath("$.msg").value("目标页面需要登录，请改用上传截图"));

        when(urlService.run(any(UrlRunCommand.class)))
                .thenThrow(new UrlException(UrlConstants.ERR_BUSY, "并发已达上限", true));

        mockMvc.perform(post("/studio/ai/url/clone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.errorCode").value(UrlConstants.ERR_BUSY))
                .andExpect(jsonPath("$.data.retryable").value(true));
    }

    @Test
    void getRunAndCancelDelegateWithCurrentTenant() throws Exception {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("runId", "run-1");
        view.put("status", "SUCCEEDED");
        view.put("fidelity", Map.of("componentMappingCoverage", 1.0, "ssim", 0.86));
        when(urlService.getRun(TENANT, "run-1")).thenReturn(view);

        mockMvc.perform(get("/studio/ai/url/runs/run-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.runId").value("run-1"))
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.data.fidelity.ssim").value(0.86));
        verify(urlService).getRun(TENANT, "run-1");

        when(urlService.cancel(TENANT, "run-1"))
                .thenReturn(Map.of("runId", "run-1", "cancelled", true, "status", "CANCELLING"));
        mockMvc.perform(post("/studio/ai/url/runs/run-1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.runId").value("run-1"))
                .andExpect(jsonPath("$.data.cancelled").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLING"));
        verify(urlService).cancel(TENANT, "run-1");
    }

    @Test
    void crossTenantRunAccessReturnsRunNotFoundEnvelope() throws Exception {
        when(urlService.getRun(TENANT, "run-x"))
                .thenThrow(new UrlException(UrlConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问"));
        when(urlService.cancel(TENANT, "run-x"))
                .thenThrow(new UrlException(UrlConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问"));

        mockMvc.perform(get("/studio/ai/url/runs/run-x"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.data.errorCode").value(UrlConstants.ERR_RUN_NOT_FOUND));
        mockMvc.perform(post("/studio/ai/url/runs/run-x/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.data.errorCode").value(UrlConstants.ERR_RUN_NOT_FOUND));
    }

    @Test
    void controllerDeclaresLoginCheckAndExpectedEndpointMappings() throws Exception {
        assertTrue(StudioAiUrlController.class.isAnnotationPresent(SaCheckLogin.class),
                "URL 控制器必须要求登录（@SaCheckLogin）");
        RequestMapping base = StudioAiUrlController.class.getAnnotation(RequestMapping.class);
        assertNotNull(base);
        assertEquals("/studio/ai/url", base.value()[0]);

        assertNotNull(StudioAiUrlController.class.getMethod("config").getAnnotation(GetMapping.class));
        PostMapping[] clone = {StudioAiUrlController.class.getMethod("cloneUrl", StudioAiUrlController.CloneRequest.class)
                .getAnnotation(PostMapping.class)};
        assertNotNull(clone[0]);
        assertEquals("/clone", clone[0].value()[0]);
        assertEquals(MediaType.APPLICATION_JSON_VALUE, clone[0].consumes()[0]);
        assertNotNull(StudioAiUrlController.class.getMethod("run", String.class).getAnnotation(GetMapping.class));
        assertNotNull(StudioAiUrlController.class.getMethod("cancel", String.class).getAnnotation(PostMapping.class));
    }
}
