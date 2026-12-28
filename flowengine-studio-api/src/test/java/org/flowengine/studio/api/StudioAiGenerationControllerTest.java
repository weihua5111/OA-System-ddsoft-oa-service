package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.generation.GenerationCancelToken;
import org.flowengine.studio.application.ai.generation.GenerationEvent;
import org.flowengine.studio.application.ai.generation.GenerationEventType;
import org.flowengine.studio.application.ai.generation.GenerationRunCommand;
import org.flowengine.studio.application.ai.generation.GenerationRunResult;
import org.flowengine.studio.application.ai.generation.StudioAiGenerationApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * STUDIO-AI-08 控制器验收：
 * ① SSE v2 真实 HTTP 帧（run_started/delta/done）与身份/命令透传；
 * ② protocol=v1 兼容投影（stage/delta/result/draft）；
 * ③ 并发准入复用 StudioAiConcurrencyGuard，超额时返回 AI_BUSY 且不调用编排服务；
 * ④ GET /runs、GET /runs/{runId}、POST /runs/{runId}/cancel 委派与投影；
 * ⑤ 非法 protocol / ID 快速失败。
 * 20261227-chenweihua
 */
@Tag("local")
class StudioAiGenerationControllerTest {

    private static final String TENANT = "t1";
    private static final String USER_ID = "1001";

    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private StudioAiGenerationApplicationService service;
    private StudioWriteActionPort actionPort;
    private StudioAiConcurrencyGuard guard;
    private StudioAiGenerationController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getUserIdStr).thenReturn(USER_ID);
        login.when(LoginHelper::isAdmin).thenReturn(false);
        service = mock(StudioAiGenerationApplicationService.class);
        actionPort = mock(StudioWriteActionPort.class);
        guard = StudioAiConcurrencyGuard.forTest(new StudioAiConcurrencyGuard.TestConfig(4, 8, 4, 2));
        controller = new StudioAiGenerationController(service, guard, actionPort);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @AfterEach
    void tearDown() {
        try {
            guard.shutdown();
        } finally {
            RequestContextHolder.resetRequestAttributes();
            login.close();
            tenant.close();
        }
    }

    /** 绑定无自定义请求头的请求上下文，使 StudioRestActionSupport 读取 requestKey/confirmCode 返回 null。 */
    private static void bindNoHeaderRequest() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @Test
    void runStreamsV2SseFramesAndReleasesAdmission() throws Exception {
        AtomicReference<GenerationRunCommand> captured = new AtomicReference<>();
        when(service.run(any(GenerationRunCommand.class), any(GenerationCancelToken.class), any()))
                .thenAnswer(invocation -> {
                    GenerationRunCommand command = invocation.getArgument(0);
                    @SuppressWarnings("unchecked")
                    Consumer<GenerationEvent> sink = invocation.getArgument(2);
                    captured.set(command);
                    sink.accept(GenerationEvent.of(GenerationEventType.RUN_STARTED,
                            "runId", "run-1", "sessionId", "session-1", "intent", command.intent().name()));
                    sink.accept(GenerationEvent.of(GenerationEventType.DELTA,
                            "text", "模型流片段", "stage", "generate", "sectionIndex", 0));
                    // 20261228-chenweihua：draft.preview 内雪花 ID 须输出为字符串（JS 精度），preview 其它数值保持 number
                    sink.accept(GenerationEvent.of(GenerationEventType.DRAFT,
                            "draftId", 555L, "targetType", "PAGE_PATCH", "baseRevision", 3,
                            "preview", Map.of("pageId", 2136374348373553154L, "projectId", 2136374347903791105L,
                                    "upserts", List.of(Map.of("id", "n1", "left", 10)))));
                    sink.accept(GenerationEvent.of(GenerationEventType.DONE,
                            "runId", "run-1", "status", "SUCCEEDED",
                            "usage", Map.of("promptTokens", 12, "completionTokens", 34, "latencyMs", 56)));
                    return succeededResult();
                });

        String body = performSse("/studio/ai/generation/run",
                "{\"prompt\":\"做一个订单列表页面\",\"intent\":\"EDIT_PAGE\",\"pageId\":\"11\",\"projectId\":\"7\","
                        + "\"providerId\":\"mock:model-a\",\"maxOutputTokens\":1024,\"sessionId\":\"session-1\"}");

        assertTrue(body.contains("event:run_started"), body);
        assertTrue(body.contains("event:delta"), body);
        assertTrue(body.contains("event:done"), body);
        assertTrue(body.indexOf("event:run_started") < body.indexOf("event:delta"), body);
        assertTrue(body.indexOf("event:delta") < body.indexOf("event:done"), body);
        assertTrue(body.contains("data:{\"runId\":\"run-1\""), "data 必须是 JSON 对象而非带引号字符串: " + body);
        assertTrue(body.contains("\"text\":\"模型流片段\""), body);
        // 20261228-chenweihua：v2 契约数值字段必须是 JSON number（不能被全局 Number→String 写成字符串）
        assertTrue(body.contains("\"sectionIndex\":0"), "sectionIndex 必须是数字: " + body);
        assertTrue(body.contains("\"promptTokens\":12"), "promptTokens 必须是数字: " + body);
        assertTrue(body.contains("\"completionTokens\":34"), "completionTokens 必须是数字: " + body);
        assertTrue(body.contains("\"latencyMs\":56"), "latencyMs 必须是数字: " + body);
        assertTrue(body.contains("\"draftId\":555"), "draftId 必须是数字: " + body);
        assertTrue(body.contains("\"baseRevision\":3"), "baseRevision 必须是数字: " + body);
        assertTrue(body.contains("\"pageId\":\"2136374348373553154\""), "preview.pageId 雪花 ID 必须是字符串: " + body);
        assertTrue(body.contains("\"projectId\":\"2136374347903791105\""), "preview.projectId 雪花 ID 必须是字符串: " + body);
        assertTrue(body.contains("\"left\":10"), "preview 内布局数值保持数字: " + body);
        assertTrue(!body.contains("event:error"), body);

        GenerationRunCommand command = captured.get();
        assertNotNull(command);
        assertEquals(TENANT, command.tenantId());
        assertEquals(1001L, command.userId());
        assertEquals(false, command.admin());
        assertEquals("EDIT_PAGE", command.intent().name());
        assertEquals(7L, command.projectId());
        assertEquals(11L, command.pageId());
        assertEquals("mock:model-a", command.modelKey());
        assertEquals("做一个订单列表页面", command.prompt());
        assertEquals(1024, command.maxOutputTokens());
        assertEquals("session-1", command.sessionId());

        // 完成后额度必须归还
        StudioAiConcurrencyGuard.Admission reacquired = guard.tryAcquire(TENANT, USER_ID);
        assertNotNull(reacquired, "SSE 完成后应释放并发额度");
        reacquired.close();
    }

    @Test
    void runWithProtocolV1ProjectsEventsIntoLegacyVocabulary() throws Exception {
        when(service.run(any(GenerationRunCommand.class), any(GenerationCancelToken.class), any()))
                .thenAnswer(invocation -> {
                    @SuppressWarnings("unchecked")
                    Consumer<GenerationEvent> sink = invocation.getArgument(2);
                    sink.accept(GenerationEvent.of(GenerationEventType.RUN_STARTED,
                            "runId", "run-1", "sessionId", "session-1", "intent", "EDIT_PAGE"));
                    sink.accept(GenerationEvent.of(GenerationEventType.DELTA,
                            "text", "模型流片段", "stage", "generate", "sectionIndex", 0));
                    sink.accept(GenerationEvent.of(GenerationEventType.DRAFT,
                            "draftId", 555L, "targetType", "PAGE_PATCH", "baseRevision", 3,
                            "preview", Map.of("added", 1)));
                    sink.accept(GenerationEvent.of(GenerationEventType.DONE,
                            "runId", "run-1", "status", "SUCCEEDED",
                            "usage", Map.of("promptTokens", 12, "completionTokens", 34, "latencyMs", 56)));
                    return succeededResult();
                });

        String body = performSse("/studio/ai/generation/run?protocol=v1",
                "{\"prompt\":\"做一个订单列表页面\",\"intent\":\"EDIT_PAGE\",\"pageId\":\"11\",\"projectId\":\"7\"}");

        assertTrue(body.contains("event:stage"), body);
        assertTrue(body.contains("event:delta"), body);
        assertTrue(body.contains("event:result"), body);
        assertTrue(body.contains("event:draft"), body);
        assertTrue(body.contains("\"preparing\""), body);
        assertTrue(body.contains("\"draftId\":\"555\""), body);
        assertTrue(body.indexOf("event:result") < body.indexOf("event:draft"), "v1 顺序应为 result 之后补发 draft: " + body);
        assertTrue(!body.contains("event:run_started"), "v1 模式不应泄露 v2 事件名: " + body);
        assertTrue(!body.contains("event:error"), body);
    }

    @Test
    void busyGuardEmitsAiBusyErrorWithoutCallingService() throws Exception {
        StudioAiConcurrencyGuard.Admission first = guard.tryAcquire(TENANT, USER_ID);
        StudioAiConcurrencyGuard.Admission second = guard.tryAcquire(TENANT, USER_ID);
        assertNotNull(first);
        assertNotNull(second);
        try {
            String body = performSse("/studio/ai/generation/run",
                    "{\"prompt\":\"做一个订单列表页面\",\"intent\":\"CREATE_PAGE\",\"projectId\":\"7\"}");
            assertTrue(body.contains("event:error"), body);
            assertTrue(body.contains("\"code\":\"AI_BUSY\""), body);
            assertTrue(body.contains("\"retryable\":true"), body);
            verify(service, never()).run(any(), any(), any());
        } finally {
            first.close();
            second.close();
        }
    }

    @Test
    void invalidProtocolAndIdsFailFast() {
        StudioAiGenerationController.RunRequest request = new StudioAiGenerationController.RunRequest();
        request.setPrompt("做一个订单列表页面");
        request.setPageId("11");

        IllegalArgumentException protocol = assertThrows(IllegalArgumentException.class,
                () -> controller.run(request, "v3"));
        assertTrue(protocol.getMessage().contains("protocol"));

        IllegalArgumentException nullBody = assertThrows(IllegalArgumentException.class,
                () -> controller.run(null, null));
        assertTrue(nullBody.getMessage().contains("请求体"));

        StudioAiGenerationController.RunRequest badPage = new StudioAiGenerationController.RunRequest();
        badPage.setPrompt("x");
        badPage.setPageId("not-a-number");
        IllegalArgumentException pageError = assertThrows(IllegalArgumentException.class,
                () -> controller.run(badPage, null));
        assertTrue(pageError.getMessage().contains("pageId"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void runsListDetailAndCancelDelegateViaActionGatewayAndProjectView() {
        bindNoHeaderRequest();
        StudioAiGeneration run = runEntity();
        Map<String, Object> runView = StudioAiGenerationController.toRunView(run);
        assertEquals("1", runView.get("id"));
        assertEquals("run-1", runView.get("runId"));
        assertEquals("7", runView.get("projectId"));
        assertEquals("11", runView.get("pageId"));
        assertEquals("555", runView.get("draftId"));
        assertEquals("SUCCEEDED", runView.get("status"));
        assertEquals("EDIT_PAGE", runView.get("intent"));
        Map<String, Object> resultSummary = (Map<String, Object>) runView.get("resultSummary");
        assertEquals(true, resultSummary.get("ok"));
        Map<String, Object> requestSummary = (Map<String, Object>) runView.get("requestSummary");
        assertEquals("EDIT_PAGE", requestSummary.get("intent"));
        assertTrue(runView.containsKey("fidelity"));

        when(actionPort.invoke(eq("studio.ai.generation.list"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("items", List.of(runView))));
        R<List<Map<String, Object>>> list = controller.runs("7", "11", "SUCCEEDED", 5);
        assertEquals(R.SUCCESS, list.getCode());
        assertEquals("run-1", list.getData().get(0).get("runId"));
        ArgumentCaptor<Map<String, Object>> listArgs = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.generation.list"), listArgs.capture(), isNull(), isNull());
        assertEquals("7", listArgs.getValue().get("projectId"));
        assertEquals("11", listArgs.getValue().get("pageId"));
        assertEquals("SUCCEEDED", listArgs.getValue().get("status"));
        assertEquals(5, listArgs.getValue().get("limit"));
        verify(service, never()).listRuns(any(), any(), any(), any(Integer.class));

        when(actionPort.invoke(eq("studio.ai.generation.detail"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", runView));
        R<Map<String, Object>> detail = controller.runDetail("run-1");
        assertEquals(R.SUCCESS, detail.getCode());
        assertEquals("run-1", detail.getData().get("runId"));
        ArgumentCaptor<Map<String, Object>> detailArgs = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.generation.detail"), detailArgs.capture(), isNull(), isNull());
        assertEquals("run-1", detailArgs.getValue().get("runId"));
        verify(service, never()).getRun(any());

        when(actionPort.invoke(eq("studio.ai.generation.cancel"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("runId", "run-1", "cancelled", true)));
        R<Map<String, Object>> cancelled = controller.cancel("run-1");
        assertEquals(R.SUCCESS, cancelled.getCode());
        assertEquals("run-1", cancelled.getData().get("runId"));
        assertEquals(true, cancelled.getData().get("cancelled"));
        verify(service, never()).cancel(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void actionGatewayFailuresProjectedAsFailureWithReceipt() {
        bindNoHeaderRequest();
        when(actionPort.invoke(eq("studio.ai.generation.cancel"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 77L, "confirmCode", "HITL-x"));
        R<Map<String, Object>> pending = controller.cancel("run-1");
        assertTrue(pending.getCode() != R.SUCCESS);
        assertTrue(pending.getMsg().contains("77"));
        assertEquals("PENDING_CONFIRMATION", pending.getData().get("status"));

        when(actionPort.invoke(eq("studio.ai.generation.detail"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_EXECUTION_FAILED", "message", "无权访问该生成记录"));
        R<Map<String, Object>> denied = controller.runDetail("run-1");
        assertTrue(denied.getCode() != R.SUCCESS);
        assertTrue(denied.getMsg().contains("无权访问"));
        verify(service, never()).getRun(any());
    }

    @Test
    void listRejectsMalformedProjectIdAndClampsLimit() {
        bindNoHeaderRequest();
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> controller.runs("bad", null, null, 20));
        assertTrue(error.getMessage().contains("projectId"));
        when(actionPort.invoke(eq("studio.ai.generation.list"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("items", List.of())));
        assertTrue(controller.runs(null, null, null, 500).getData().isEmpty());
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(actionPort).invoke(eq("studio.ai.generation.list"), args.capture(), isNull(), isNull());
        assertEquals(50, args.getValue().get("limit"), "limit 必须夹紧到契约最大值 50");
    }

    private String performSse(String url, String json) throws Exception {
        MvcResult result = mockMvc.perform(post(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(request().asyncStarted())
                .andReturn();
        // 20261227-chenweihua 异步 SSE 必须等 asyncDispatch 完成再读响应体，否则会读到半帧
        if (result.getRequest().isAsyncStarted()) {
            mockMvc.perform(asyncDispatch(result)).andExpect(status().isOk());
        }
        return decodeBody(result);
    }

    /** SSE 响应未声明 charset，MockHttpServletResponse.getContentAsString() 会按 ISO-8859-1 解码，这里显式按 UTF-8 读取。 */
    private static String decodeBody(MvcResult result) throws Exception {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static GenerationRunResult succeededResult() {
        AiGenerationResult aiResult = new AiGenerationResult(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.PAGE,
                List.of(new AiGeneratedNode("n_text", "text", null, "标题", 10, 10, 120, 32, 0,
                        Map.of(), Map.of("text", "订单管理"))),
                List.of());
        return new GenerationRunResult(
                "run-1",
                GenerationStatus.SUCCEEDED,
                null,
                555L,
                11L,
                7L,
                "{\"added\":1}",
                aiResult,
                null,
                runEntity());
    }

    private static StudioAiGeneration runEntity() {
        return new StudioAiGeneration()
                .setId(1L)
                .setRunId("run-1")
                .setProjectId(7L)
                .setPageId(11L)
                .setDraftId(555L)
                .setSessionId("session-1")
                .setUserId(USER_ID)
                .setIntent("EDIT_PAGE")
                .setStatus("SUCCEEDED")
                .setModelKey("mock:model-a")
                .setPromptTokens(12)
                .setCompletionTokens(34)
                .setLatencyMs(56)
                .setRepairCount(0)
                .setErrorCode(null)
                .setRequestSummaryJson("{\"intent\":\"EDIT_PAGE\",\"promptLength\":9}")
                .setResultSummaryJson("{\"ok\":true,\"repairs\":0,\"draftId\":555}")
                .setCreatedBy(USER_ID)
                .setCreateTime(LocalDateTime.of(2026, 12, 27, 12, 0))
                .setUpdateTime(LocalDateTime.of(2026, 12, 27, 12, 1))
                .setDelFlag(0);
    }
}
