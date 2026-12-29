package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.service.AiRunAppService;
import org.flowengine.workai.application.service.AiRunBlockComposer;
import org.flowengine.workai.application.service.AiRunPlanner;
import org.flowengine.workai.application.service.AiWorkflowEngine;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.application.support.AiRunFailure;
import org.flowengine.workai.application.support.AiRunSpecCatalog;
import org.flowengine.workai.application.support.AiRunSpecCatalog.AgentManifest;
import org.flowengine.workai.domain.model.ai.AiModels.Model;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.model.ai.AiModels.Provider;
import org.flowengine.workai.domain.model.ai.AiModels.ProviderWithKey;
import org.flowengine.workai.domain.model.ai.AiRunModels.AgentRun;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunEvent;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamOptions;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.Usage;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 工作包 C 高级编排单测（PLAN §1.1/§1.2），全部内存 Mock、0 网络：
 * 链式模板与 schema 路径匹配、端到端占位符解析/未解析失败、retry 语义、
 * hybrid 三路径与 plan.degraded、LLM 抽取建议/评审 advisory 不覆盖确定性结论、预算跳过。
 */
@Tag("local")
class AiChainAdvancedTest {

    private static final String TENANT = "t1";
    private static final String CHAIN_PROMPT = "我的待办里挑一条最紧急的，先做预审，再给审批摘要";
    private static final ObjectMapper OM = new ObjectMapper();

    private AiRunAppServiceTest.InMemoryRunRepo repo;
    private AiChatRepository chatRepo;
    private OaActionGateway actionGateway;
    private AiLlmGateway llm;
    private AiWorkflowEngine engine;
    private AiRunSpecCatalog catalog;
    private AiRunPlanner planner;
    private AiRunAppService service;
    private AgentManifest copilot;
    private ModelConnection conn;

    private final Map<String, Map<String, Object>> lastArgs = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> invokeCounts = new ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicLong ids = new java.util.concurrent.atomic.AtomicLong(5000);

    @BeforeEach
    void setUp() {
        repo = new AiRunAppServiceTest.InMemoryRunRepo();
        chatRepo = mock(AiChatRepository.class);
        actionGateway = mock(OaActionGateway.class);
        llm = mock(AiLlmGateway.class);
        engine = mock(AiWorkflowEngine.class);
        catalog = new AiRunSpecCatalog("");
        copilot = catalog.agent("workflow-copilot");
        planner = new AiRunPlanner(catalog, llm, engine);
        service = new AiRunAppService(repo, chatRepo, actionGateway, planner, new AiRunBlockComposer(),
                catalog, "workflow-copilot", 2, 8, 15000L);
        Provider provider = new Provider(1L, "P1", "prov", "OPENAI", "https://example.invalid", "sk-****",
                30, 1024, "0", 1, "");
        Model model = new Model(2L, 1L, "P1", "m1", "模型1", "chat", 8000, 1024,
                BigDecimal.ZERO, BigDecimal.ZERO, "1", "0", 1, "");
        conn = new ModelConnection(new ProviderWithKey(provider, "sk-test"), model);
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    // ==================== 1. 确定性链式模板 + schema 路径匹配 ====================

    @Test
    void deterministicChainTemplateProducesFourStepsWithSchemaMatchingPaths() throws Exception {
        AiRunPlanner.PlanResult pr = planner.plan(TENANT, "auto", CHAIN_PROMPT, Map.of(), copilot);
        List<Map<String, Object>> plan = pr.plan();
        assertEquals(4, plan.size(), "应输出 4 步链");
        assertEquals(List.of("s1", "s2", "s3", "s4"), plan.stream().map(s -> str(s.get("stepId"))).toList());
        assertEquals(List.of("workflow.todo.list", "workflow.inst.detail", "workflow.precheck",
                "workflow.task.brief"), plan.stream().map(s -> str(s.get("capabilityId"))).toList());

        Map<String, Object> s1 = plan.get(0);
        Map<String, Object> s2 = plan.get(1);
        Map<String, Object> s3 = plan.get(2);
        Map<String, Object> s4 = plan.get(3);
        assertEquals(List.of("s1"), s2.get("dependsOn"));
        assertEquals(List.of("s1", "s2"), s3.get("dependsOn"));
        assertEquals(List.of("s1"), s4.get("dependsOn"));

        @SuppressWarnings("unchecked")
        Map<String, Object> s2Args = (Map<String, Object>) s2.get("args");
        @SuppressWarnings("unchecked")
        Map<String, Object> s3Args = (Map<String, Object>) s3.get("args");
        @SuppressWarnings("unchecked")
        Map<String, Object> s4Args = (Map<String, Object>) s4.get("args");
        assertEquals("{{steps.s1.data.todos[0].instId}}", s2Args.get("instId"));
        assertEquals("{{steps.s1.data.todos[0].taskId}}", s4Args.get("taskId"));
        @SuppressWarnings("unchecked")
        Map<String, Object> formData = (Map<String, Object>) s3Args.get("formData");
        assertEquals("{{steps.s1.data.todos[0].instId}}", formData.get("instanceId"));
        assertEquals("{{steps.s1.data.todos[0].taskId}}", formData.get("taskId"));
        assertEquals("{{steps.s2.data.instance.instId}}", formData.get("instId"));

        // 路径必须在真实 output.json 中存在
        JsonNode todoOut = readSchema("workflow.todo.list.output.json");
        JsonNode detailOut = readSchema("workflow.inst.detail.output.json");
        assertPathExists(todoOut, "properties.todos.items.properties.taskId");
        assertPathExists(todoOut, "properties.todos.items.properties.processInstanceId");
        assertPathExists(todoOut, "properties.todos.items.properties.instId");
        assertPathExists(detailOut, "properties.instance.properties.instId");
        // 目标入参 schema 字段名/类型匹配
        JsonNode detailIn = readSchema("workflow.inst.detail.input.json");
        assertTrue(detailIn.path("required").toString().contains("instId"));
        assertEquals("string", detailIn.path("properties").path("instId").path("type").asText());
        JsonNode briefIn = readSchema("workflow.task.brief.input.json");
        assertTrue(briefIn.path("required").toString().contains("taskId"));
        assertEquals("string", briefIn.path("properties").path("taskId").path("type").asText());
        JsonNode precheckIn = readSchema("workflow.precheck.input.json");
        assertEquals("object", precheckIn.path("properties").path("formData").path("type").asText());

        // 计划整体通过统一确定性校验（含 schema 与链引用）
        planner.validateExecutable(plan, copilot);
    }

    @Test
    void chainIntentRequiresAllThreeSignalsOtherwiseSingleStep() {
        // 只有待办+摘要，缺预审 → 不产生 4 步链（WFCP-205 口径保持单步 brief）
        AiRunPlanner.PlanResult onlyBrief = planner.plan(TENANT, "auto",
                "我的待办里挑一条最紧急的，给我审批摘要", Map.of(), copilot);
        assertEquals(1, onlyBrief.plan().size());
        assertEquals("workflow.task.brief", onlyBrief.plan().get(0).get("capabilityId"));

        // 有待办+预审，缺摘要 → 单步 precheck
        AiRunPlanner.PlanResult onlyPrecheck = planner.plan(TENANT, "auto",
                "帮我从待办里挑第一条做预审", Map.of(), copilot);
        assertEquals(1, onlyPrecheck.plan().size());
        assertEquals("workflow.precheck", onlyPrecheck.plan().get(0).get("capabilityId"));
    }

    // ==================== 2. 端到端链式执行：成功解析 + chain.resolved ====================

    @Test
    void chainExecutionResolvesPlaceholdersAndEmitsEvent() throws Exception {
        stubReadGateway(Map.of(
                "workflow.todo.list", todoData("T-1", "HEX-INST-1"),
                "workflow.inst.detail", Map.of("instance", Map.of("instId", "INST-1", "name", "请假")),
                "workflow.precheck", precheckData("PASS", "LOW"),
                "workflow.task.brief", briefData()));
        AiContext ctx = ctx();

        Map<String, Object> created = service.create(ctx, body(CHAIN_PROMPT, "auto"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());

        // s2 必须使用 hex instId（HEX-INST-1），而不是引擎数字号 processInstanceId（112525）
        assertEquals("HEX-INST-1", lastArgs.get("workflow.inst.detail").get("instId"));
        assertEquals("T-1", lastArgs.get("workflow.task.brief").get("taskId"));
        @SuppressWarnings("unchecked")
        Map<String, Object> formData = (Map<String, Object>) lastArgs.get("workflow.precheck").get("formData");
        assertEquals("HEX-INST-1", formData.get("instanceId"));
        assertEquals("T-1", formData.get("taskId"));
        assertEquals("INST-1", formData.get("instId"));
        assertEquals(1, invokeCounts.get("workflow.todo.list").get());

        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 200);
        long resolvedEvents = events.stream().filter(e -> "chain.resolved".equals(e.eventType())).count();
        assertEquals(3, resolvedEvents, "s2/s3/s4 各一条 chain.resolved");
        JsonNode resolved = findEvent(events, "chain.resolved");
        assertTrue(resolved.toString().contains("todos.0.instId"));
        assertEquals(4, events.stream().filter(e -> "tool.completed".equals(e.eventType())).count());
    }

    @Test
    void unresolvedPlaceholderFailsRunAndSkipsDependentSteps() throws Exception {
        // s1 待办行缺 instId（关联不到实例的诚实 null 场景）：s2 占位符无法解析。
        // 注意 Map.of 不允许 null 值，这里必须用可变 LinkedHashMap 显式放 null。
        Map<String, Object> unresolvedRow = new LinkedHashMap<>();
        unresolvedRow.put("taskId", "T-1");
        unresolvedRow.put("taskName", "无实例");
        unresolvedRow.put("instId", null);
        Map<String, Object> unresolvedTodoData = new LinkedHashMap<>();
        unresolvedTodoData.put("count", 1);
        unresolvedTodoData.put("dataReady", true);
        unresolvedTodoData.put("sourceRefs", List.of());
        unresolvedTodoData.put("todos", List.of(unresolvedRow));
        stubReadGateway(Map.of("workflow.todo.list", unresolvedTodoData));
        AiContext ctx = ctx();
        Map<String, Object> created = service.create(ctx, body(CHAIN_PROMPT, "auto"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);

        assertEquals("failed", run.getStatus());
        assertEquals("AI_CHAIN_INPUT_UNRESOLVED", run.getErrorCode());
        assertTrue(run.getErrorMessage().contains("s2"), run.getErrorMessage());
        assertTrue(run.getErrorMessage().contains("{{steps.s1.data.todos[0].instId}}"),
                run.getErrorMessage());
        // s1 已执行；s2/s3/s4 均未调用
        assertEquals(1, invokeCounts.get("workflow.todo.list").get());
        assertFalse(invokeCounts.containsKey("workflow.inst.detail"));
        assertFalse(invokeCounts.containsKey("workflow.precheck"));
        assertFalse(invokeCounts.containsKey("workflow.task.brief"));
        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 200);
        assertNotNull(findEvent(events, "run.failed"));
    }

    // ==================== 3. retry 语义 ====================

    @Test
    void retryOnlyFailedAndRerunsFromFailedIndexWithMeta() throws Exception {
        String runCode = "run-retry-ok";
        AgentRun seeded = seedFailedChainRun(runCode, 1);
        stubReadGateway(Map.of(
                "workflow.inst.detail", Map.of("instance", Map.of("instId", "INST-1")),
                "workflow.precheck", precheckData("PASS", "LOW"),
                "workflow.task.brief", briefData()));

        Map<String, Object> view = service.retry(ctx(), runCode, Map.of());
        assertEquals("planning", view.get("status"));
        // 同步翻转后立即重复重试 → 409
        ServiceException dup = assertThrows(ServiceException.class,
                () -> service.retry(ctx(), runCode, Map.of()));
        assertEquals(409, dup.getCode());
        assertTrue(dup.getMessage().contains("AI_RUN_NOT_RETRYABLE"), dup.getMessage());

        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());
        // s1 不重跑，s2/s3/s4 从失败步重新执行
        assertFalse(invokeCounts.containsKey("workflow.todo.list"), "失败步之前的 s1 不应重跑");
        assertEquals(1, invokeCounts.get("workflow.inst.detail").get());
        assertEquals(1, invokeCounts.get("workflow.precheck").get());
        assertEquals(1, invokeCounts.get("workflow.task.brief").get());
        assertEquals("PI-1", lastArgs.get("workflow.inst.detail").get("instId"));

        JsonNode meta = OM.readTree(run.getMetaJson());
        assertEquals(runCode, meta.path("retryOf").asText());
        assertEquals(1, meta.path("startIndex").asInt());
        assertEquals(1, meta.path("retryCount").asInt());
        List<RunEvent> events = repo.listEvents(TENANT, seeded.getId(), 0, 200);
        assertNotNull(findEvent(events, "run.retry"));
    }

    @Test
    void retryRejectsNonFailedRunWith409() {
        AgentRun completed = baseRun("run-retry-done", "completed");
        completed.setPlanJson("[]");
        repo.insertRun(TENANT, completed);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.retry(ctx(), "run-retry-done", Map.of()));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("AI_RUN_NOT_RETRYABLE"));
    }

    @Test
    void retryWithoutPlanRejected() {
        AgentRun failed = baseRun("run-retry-noplan", "failed");
        failed.setPlanJson(null);
        repo.insertRun(TENANT, failed);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.retry(ctx(), "run-retry-noplan", Map.of()));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("AI_RUN_NOT_RETRYABLE"));
    }

    // ==================== 4. hybrid 三路径 + plan.degraded ====================

    @Test
    void hybridUsesModelWhenAvailable() {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        stubModelStream("[{\"stepId\":\"s1\",\"capabilityId\":\"workflow.todo.list\","
                + "\"args\":{\"limit\":5},\"reason\":\"x\"}]");
        AiRunPlanner.PlanResult pr = planner.plan(TENANT, "hybrid", "查看我的待办 5 条", Map.of(), copilot);
        assertEquals(AiRunPlanner.LLM_PLANNER_ID, pr.planner());
        assertFalse(pr.llmMeta().get("llmDegraded") instanceof Boolean b && b);
        assertEquals(Boolean.FALSE, pr.llmMeta().get("llmDegraded"));
        assertEquals("hybrid", pr.llmMeta().get("requestedMode"));
        assertEquals(Boolean.TRUE, pr.llmMeta().get("llmUsed"));
    }

    @Test
    void hybridWithoutModelSkipsAndKeepsDeterministic() {
        when(engine.resolveConn(TENANT, null)).thenReturn(null);
        AiRunPlanner.PlanResult pr = planner.plan(TENANT, "hybrid", "查看我的待办 5 条", Map.of(), copilot);
        assertEquals(AiRunPlanner.DETERMINISTIC_PLANNER_ID, pr.planner());
        assertEquals(Boolean.FALSE, pr.llmMeta().get("llmDegraded"));
        assertEquals("AI_MODEL_UNAVAILABLE", pr.llmMeta().get("llmSkipped"));
        assertEquals("hybrid", pr.llmMeta().get("requestedMode"));
        verifyNoInteractions(llm);
    }

    @Test
    void hybridTimeoutDegradesWithMeta() {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        when(llm.stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull()))
                .thenThrow(new RuntimeException(new SocketTimeoutException("timeout")));
        AiRunPlanner.PlanResult pr = planner.plan(TENANT, "hybrid", "查看我的待办 5 条", Map.of(), copilot);
        assertEquals(AiRunPlanner.DETERMINISTIC_PLANNER_ID, pr.planner());
        assertEquals(Boolean.TRUE, pr.llmMeta().get("llmDegraded"));
        assertEquals("AI_MODEL_TIMEOUT",
                ((Map<?, ?>) pr.llmMeta().get("llmError")).get("code"));
        assertEquals("hybrid", pr.llmMeta().get("requestedMode"));
    }

    @Test
    void hybridInvalidOutputDegradesAfterRepair() {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        stubModelStream("不是 JSON", "还是非法");
        AiRunPlanner.PlanResult pr = planner.plan(TENANT, "hybrid", "查看我的待办", Map.of(), copilot);
        assertEquals(AiRunPlanner.DETERMINISTIC_PLANNER_ID, pr.planner());
        assertEquals(Boolean.TRUE, pr.llmMeta().get("llmDegraded"));
        assertEquals("AI_PLAN_INVALID",
                ((Map<?, ?>) pr.llmMeta().get("llmError")).get("code"));
    }

    @Test
    void hybridNoModelSkipsWithoutDegradedEvent() throws Exception {
        when(engine.resolveConn(TENANT, null)).thenReturn(null);
        stubReadGateway(Map.of("workflow.todo.list", todoData("T-1", "PI-1")));
        Map<String, Object> created = service.create(ctx(), body("查看我的待办 5 条", "hybrid"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());
        JsonNode meta = OM.readTree(run.getMetaJson());
        assertEquals("hybrid", meta.path("requestedMode").asText());
        assertEquals(false, meta.path("llmDegraded").asBoolean());
        assertEquals("AI_MODEL_UNAVAILABLE", meta.path("llmSkipped").asText());
        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 200);
        // 无模型属于 skipped（llmDegraded=false），不追加 plan.degraded；降级事件仅用于模型失败/非法
        assertNull(findEvent(events, "plan.degraded"));
    }

    @Test
    void hybridTimeoutAppendsPlanDegradedEventAndMeta() throws Exception {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        when(llm.stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull()))
                .thenThrow(new RuntimeException(new SocketTimeoutException("timeout")));
        stubReadGateway(Map.of("workflow.todo.list", todoData("T-1", "PI-1")));
        Map<String, Object> created = service.create(ctx(), body("查看我的待办 5 条", "hybrid"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());
        JsonNode meta = OM.readTree(run.getMetaJson());
        assertEquals(true, meta.path("llmDegraded").asBoolean());
        assertEquals("AI_MODEL_TIMEOUT", meta.path("llmError").path("code").asText());
        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 200);
        JsonNode degraded = findEvent(events, "plan.degraded");
        assertNotNull(degraded);
        assertEquals("AI_MODEL_TIMEOUT", degraded.path("code").asText());
    }

    // ==================== 5. advisory：抽取建议不覆盖确定性字段 ====================

    @Test
    void prefillSuggestionsDoNotOverrideDeterministicFields() throws Exception {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        stubReadGateway(Map.of("workflow.form.prefill", prefillData()));
        stubModelStream("{\"suggestions\":["
                + "{\"field\":\"amount\",\"value\":9999,\"confidence\":0.95},"
                + "{\"field\":\"reason\",\"value\":\"出差事由补充\",\"confidence\":0.72}]}");

        Map<String, Object> created = service.create(ctx(),
                body("智能发起预填：帮我填一张出差申请单", "auto"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());

        JsonNode event = findToolCompleted(repo, run.getId(), "workflow.form.prefill");
        JsonNode result = event.path("result");
        // 确定性字段原样保留（同名 amount 未被模型覆盖）
        JsonNode fields = result.path("data").path("fields");
        assertEquals("8000", fields.get(0).path("value").asText());
        // 建议仅在 result.modelSuggestions，且过滤同名 amount
        JsonNode suggestions = result.path("modelSuggestions");
        assertEquals(1, suggestions.size());
        assertEquals("reason", suggestions.get(0).path("field").asText());
        assertEquals("MODEL", suggestions.get(0).path("origin").asText());
        assertEquals(true, suggestions.get(0).path("advisory").asBoolean());
        assertEquals(0.72, suggestions.get(0).path("confidence").asDouble(), 0.001);
        assertEquals("USED", result.path("llm").path("status").asText());
        // 建议不得写入确定性 data
        assertFalse(result.path("data").has("modelSuggestions"));
    }

    @Test
    void prefillModelFailureDegradesButStepSucceeds() throws Exception {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        when(llm.stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull()))
                .thenThrow(new RuntimeException("boom"));
        stubReadGateway(Map.of("workflow.form.prefill", prefillData()));

        Map<String, Object> created = service.create(ctx(),
                body("智能发起预填：帮我填一张出差申请单", "auto"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());

        JsonNode event = findToolCompleted(repo, run.getId(), "workflow.form.prefill");
        JsonNode result = event.path("result");
        assertEquals("DEGRADED", result.path("llm").path("status").asText());
        assertEquals("AI_MODEL_UNAVAILABLE", result.path("llm").path("code").asText());
        assertTrue(result.path("llm").path("notice").asText().contains("确定性结果"),
                result.path("llm").path("notice").asText());
        assertEquals(0, result.path("modelSuggestions").size());
        // 确定性结果仍在
        assertEquals("8000", result.path("data").path("fields").get(0).path("value").asText());
    }

    // ==================== 6. advisory：评审意见不改规则结论 ====================

    @Test
    void reviewAdviceIsSeparateBlockAndNeverChangesVerdict() throws Exception {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        stubReadGateway(Map.of("workflow.precheck", precheckData("BLOCK", "HIGH")));
        stubModelStream("{\"summary\":\"模型总体看法\",\"riskPoints\":[\"金额偏高\"],"
                + "\"suggestions\":[\"补充合同与发票\"]}");

        Map<String, Object> created = service.create(ctx(),
                body("流程预审 formKey=leave amount=12000 title=请假申请", "auto"));
        String runCode = String.valueOf(created.get("runId"));
        AgentRun run = awaitTerminal(runCode, 10_000);
        assertEquals("completed", run.getStatus(), run.getErrorMessage());

        JsonNode event = findToolCompleted(repo, run.getId(), "workflow.precheck");
        JsonNode result = event.path("result");
        // 确定性结论原样
        assertEquals("BLOCK", result.path("data").path("verdict").asText());
        assertEquals("HIGH", result.path("data").path("riskLevel").asText());
        // 独立 advisory 块
        JsonNode review = result.path("llmReview");
        assertTrue(review.path("advisory").asBoolean());
        assertTrue(review.path("notice").asText().contains("AI 建议，不改变规则结论"));
        assertEquals("模型总体看法", review.path("summary").asText());
        assertEquals("金额偏高", review.path("riskPoints").get(0).asText());
        assertEquals("补充合同与发票", review.path("suggestions").get(0).asText());
        assertEquals("USED", review.path("llm").path("status").asText());
        // 不得回写确定性 data
        assertFalse(result.path("data").has("llmReview"));
    }

    @Test
    void advisoryBudgetExceededSkipsModelWithoutCall() {
        when(engine.resolveConn(TENANT, null)).thenReturn(conn);
        AiRunPlanner.AdvisoryResult advice = planner.advisePrefill(TENANT, "prompt", prefillData(),
                copilot, copilot.maxTokensPerTask(), System.currentTimeMillis() + 60_000L);
        assertEquals("DEGRADED", advice.payload().get("llm") instanceof Map<?, ?> m
                ? m.get("status") : null);
        @SuppressWarnings("unchecked")
        Map<String, Object> llmMeta = (Map<String, Object>) advice.payload().get("llm");
        assertEquals("AI_BUDGET_EXCEEDED", llmMeta.get("code"));
        verifyNoInteractions(this.llm);
    }

    // ==================== helpers ====================

    private AiContext ctx() {
        return new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
    }

    private Map<String, Object> body(String prompt, String mode) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("prompt", prompt);
        b.put("mode", mode);
        b.put("client", "web");
        return b;
    }

    private void stubModelStream(String... contents) {
        StreamResult[] results = new StreamResult[contents.length];
        for (int i = 0; i < contents.length; i++) {
            results[i] = new StreamResult(contents[i], null, null, new Usage(10, 5), "stop");
        }
        when(llm.stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull())).thenReturn(results[0],
                java.util.Arrays.copyOfRange(results, 1, results.length));
    }

    private void stubReadGateway(Map<String, Object> resultByCode) {
        when(actionGateway.runAsApplicant(anyString(), anyLong(), any())).thenAnswer(
                inv -> ((Supplier<?>) inv.getArgument(2)).get());
        when(actionGateway.invokeAction(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), any(), anyBoolean())).thenAnswer(inv -> {
            String code = inv.getArgument(2);
            @SuppressWarnings("unchecked")
            Map<String, Object> args = inv.getArgument(4);
            lastArgs.put(code, args);
            invokeCounts.computeIfAbsent(code, k -> new AtomicInteger()).incrementAndGet();
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) resultByCode.getOrDefault(code,
                    Map.of("dataReady", true, "sourceRefs", List.of()));
            return Map.of("status", "SUCCESS", "traceId", "tr-" + code,
                    "invocationId", "inv-" + code, "result", result);
        });
    }

    private AgentRun awaitTerminal(String runCode, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        AgentRun run = null;
        while (System.currentTimeMillis() < deadline) {
            run = repo.findRunByCode(TENANT, runCode);
            if (run != null && List.of("completed", "failed", "cancelled").contains(run.getStatus())) {
                return run;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("等待运行终态超时: " + runCode + " status="
                + (run == null ? null : run.getStatus()));
    }

    private JsonNode findEvent(List<RunEvent> events, String type) throws Exception {
        for (RunEvent e : events) {
            if (type.equals(e.eventType())) {
                return OM.readTree(e.payloadJson());
            }
        }
        return null;
    }

    private JsonNode findToolCompleted(AiRunAppServiceTest.InMemoryRunRepo repo, Long runId, String cap)
            throws Exception {
        List<RunEvent> events = repo.listEvents(TENANT, runId, 0, 200);
        for (RunEvent e : events) {
            if ("tool.completed".equals(e.eventType())) {
                JsonNode node = OM.readTree(e.payloadJson());
                if (cap.equals(node.path("capabilityId").asText())) {
                    return node;
                }
            }
        }
        throw new AssertionError("缺少 tool.completed: " + cap);
    }

    private JsonNode readSchema(String fileName) throws Exception {
        Path p = catalog.specDir().resolve("schema/action").resolve(fileName);
        return OM.readTree(p.toFile());
    }

    private void assertPathExists(JsonNode root, String dotted) {
        JsonNode cur = root;
        for (String seg : dotted.split("\\.")) {
            cur = cur.path(seg);
            assertFalse(cur.isMissingNode(), "schema 路径不存在: " + dotted + "（段 " + seg + "）");
        }
    }

    private static Map<String, Object> todoData(String taskId, String instId) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("taskId", taskId);
        row.put("taskName", "请假审批");
        // 旧字段保留引擎数字号语义；instId 为 fe_wf_inst_info hex 业务主键（D1b）。
        row.put("processInstanceId", "112525");
        row.put("instId", instId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", 1);
        data.put("dataReady", true);
        data.put("sourceRefs", List.of(Map.of("type", "workflowTask", "id", taskId)));
        data.put("todos", List.of(row));
        return data;
    }

    private static Map<String, Object> precheckData(String verdict, String riskLevel) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dataReady", true);
        data.put("sourceRefs", List.of(Map.of("type", "rule", "id", "AMOUNT")));
        data.put("verdict", verdict);
        data.put("riskScore", "BLOCK".equals(verdict) ? 90 : 12);
        data.put("riskLevel", riskLevel);
        data.put("checks", List.of());
        data.put("summary", "确定性预审结论");
        return data;
    }

    private static Map<String, Object> briefData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dataReady", true);
        data.put("sourceRefs", List.of());
        data.put("taskId", "T-1");
        data.put("summary", "审批摘要");
        data.put("riskPoints", List.of());
        return data;
    }

    private static Map<String, Object> prefillData() {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("key", "amount");
        field.put("label", "金额");
        field.put("value", "8000");
        field.put("confidence", 0.9);
        field.put("source", "text");
        field.put("required", false);
        field.put("needsConfirm", false);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dataReady", true);
        data.put("sourceRefs", List.of(Map.of("type", "text", "id", "src-1")));
        data.put("fields", List.of(field));
        data.put("notices", List.of());
        return data;
    }

    private AgentRun baseRun(String runCode, String status) {
        AgentRun run = new AgentRun();
        run.setId(ids.incrementAndGet());
        run.setRunCode(runCode);
        run.setUserId(100L);
        run.setTriggerType("RUN");
        run.setStatus(status);
        run.setRunMode("auto");
        run.setAgentCode("workflow-copilot");
        run.setInputText(CHAIN_PROMPT);
        run.setStateJson("{\"sourceRefs\":[],\"notes\":[]}");
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("mode", "auto");
        meta.put("planner", AiRunPlanner.DETERMINISTIC_PLANNER_ID);
        meta.put("startedAt", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        meta.put("stepCount", 4);
        run.setMetaJson(AiJson.toJson(meta));
        run.setCreateTime(LocalDateTime.now());
        return run;
    }

    private AgentRun seedFailedChainRun(String runCode, int failedIndex) {
        AgentRun run = baseRun(runCode, "failed");
        run.setErrorCode("AI_CHAIN_INPUT_UNRESOLVED");
        run.setErrorMessage("模拟失败");
        List<Map<String, Object>> plan = new ArrayList<>();
        plan.add(chainStep("s1", "workflow.todo.list", Map.of("limit", 5), null));
        plan.add(chainStep("s2", "workflow.inst.detail",
                Map.of("instId", "{{steps.s1.data.todos[0].instId}}"), List.of("s1")));
        plan.add(chainStep("s3", "workflow.precheck",
                Map.of("formData", Map.of(
                        "instanceId", "{{steps.s1.data.todos[0].instId}}",
                        "taskId", "{{steps.s1.data.todos[0].taskId}}",
                        "instId", "{{steps.s2.data.instance.instId}}")),
                List.of("s1", "s2")));
        plan.add(chainStep("s4", "workflow.task.brief",
                Map.of("taskId", "{{steps.s1.data.todos[0].taskId}}"), List.of("s1")));
        run.setPlanJson(AiJson.toJson(plan));

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("sourceRefs", new ArrayList<>());
        state.put("notes", new ArrayList<>());
        state.put("failedStepIndex", failedIndex);
        state.put("currentStepIndex", failedIndex);
        Map<String, Object> stepResults = new LinkedHashMap<>();
        stepResults.put("s1", todoData("T-1", "PI-1"));
        state.put("stepResults", stepResults);
        run.setStateJson(AiJson.toJson(state));
        repo.insertRun(TENANT, run);
        return run;
    }

    private static Map<String, Object> chainStep(String id, String cap, Map<String, Object> args,
                                                 List<String> dependsOn) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("stepId", id);
        s.put("capabilityId", cap);
        s.put("args", args);
        if (dependsOn != null) {
            s.put("dependsOn", dependsOn);
        }
        return s;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
