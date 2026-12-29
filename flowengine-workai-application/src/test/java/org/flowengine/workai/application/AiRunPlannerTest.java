package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.flowengine.workai.application.service.AiRunBlockComposer;
import org.flowengine.workai.application.service.AiRunPlanner;
import org.flowengine.workai.application.service.AiWorkflowEngine;
import org.flowengine.workai.application.support.AiRunFailure;
import org.flowengine.workai.application.support.AiRunSpecCatalog;
import org.flowengine.workai.application.support.AiRunSpecCatalog.AgentManifest;
import org.flowengine.workai.domain.model.ai.AiModels.Model;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.model.ai.AiModels.Provider;
import org.flowengine.workai.domain.model.ai.AiModels.ProviderWithKey;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamOptions;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.Usage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * P2-2b Planner 单测：model 模式不静默回退、模型未配置/超时、计划解析与 1 次修复、
 * 白名单拒绝、token 预算、确定性规则命中与空计划。
 */
@Tag("local")
class AiRunPlannerTest {

    private AiRunSpecCatalog catalog;
    private AiLlmGateway gateway;
    private AiWorkflowEngine engine;
    private AiRunPlanner planner;
    private AgentManifest copilot;
    private ModelConnection conn;

    @TempDir
    Path tempSpecDir;

    /** W5 临时契约环境：在 JUnit 临时目录放置最小 action/manifest 契约，不依赖 W0 spec 落盘与业务数据。 */
    private record W5Env(AiRunPlanner planner, AgentManifest manifest) {
    }

    @BeforeEach
    void setUp() {
        catalog = new AiRunSpecCatalog("");
        gateway = mock(AiLlmGateway.class);
        engine = mock(AiWorkflowEngine.class);
        planner = new AiRunPlanner(catalog, gateway, engine);
        copilot = catalog.agent("workflow-copilot");
        assertNotNull(copilot, "workflow-copilot manifest 必须存在于 spec/agents");
        Provider provider = new Provider(1L, "P1", "prov", "OPENAI", "https://example.invalid", "sk-****",
                30, 1024, "0", 1, "");
        Model model = new Model(2L, 1L, "P1", "m1", "模型1", "chat", 8000, 1024,
                BigDecimal.ZERO, BigDecimal.ZERO, "1", "0", 1, "");
        conn = new ModelConnection(new ProviderWithKey(provider, "sk-test"), model);
    }

    private void stubModelStream(StreamResult... results) {
        when(gateway.stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull())).thenReturn(results[0], java.util.Arrays.copyOfRange(results, 1, results.length));
    }

    private static StreamResult result(String content, int promptTokens, int completionTokens) {
        return new StreamResult(content, null, null, new Usage(promptTokens, completionTokens), "stop");
    }

    @Test
    void modelModeFailsFastWhenNoModelConfigured() {
        when(engine.resolveConn("t1", null)).thenReturn(null);
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> planner.plan("t1", "model", "查看我的待办", Map.of(), copilot));
        assertEquals("AI_MODEL_UNAVAILABLE", f.code());
        assertEquals(503, f.httpCode());
        assertTrue(f.retryable());
        verifyNoInteractions(gateway);
    }

    @Test
    void modelTimeoutMapsToAiModelTimeout() {
        when(engine.resolveConn("t1", null)).thenReturn(conn);
        when(gateway.stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull()))
                .thenThrow(new RuntimeException(new SocketTimeoutException("Read timed out")));
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> planner.plan("t1", "model", "查看我的待办", Map.of(), copilot));
        assertEquals("AI_MODEL_TIMEOUT", f.code());
        assertEquals(504, f.httpCode());
        assertTrue(f.retryable());
    }

    @Test
    void modelInvalidPlanIsRepairedOnce() {
        when(engine.resolveConn("t1", null)).thenReturn(conn);
        String invalid = "```json\n[{\"stepId\":\"s1\",\"capabilityId\":\"workflow.todo.list\",\"args\":{},\"reason\":\"x\"}]\n```";
        String valid = "[{\"stepId\":\"s1\",\"capabilityId\":\"workflow.todo.list\",\"args\":{\"limit\":5},\"reason\":\"查看待办\"}]";
        stubModelStream(result(invalid, 100, 40), result(valid, 120, 50));
        AiRunPlanner.PlanResult pr = planner.plan("t1", "model", "查看我的待办 5 条", Map.of(), copilot);
        assertTrue(pr.repairedPlan());
        assertEquals(AiRunPlanner.LLM_PLANNER_ID, pr.planner());
        assertEquals("P1", pr.provider());
        assertEquals("m1", pr.model());
        assertEquals(1, pr.plan().size());
        assertEquals("workflow.todo.list", pr.plan().get(0).get("capabilityId"));
        verify(gateway, times(2)).stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull());
    }

    @Test
    void modelInvalidPlanTwiceFailsWithAiPlanInvalid() {
        when(engine.resolveConn("t1", null)).thenReturn(conn);
        stubModelStream(result("不是 JSON 数组", 50, 20), result("[{\"stepId\":\"bad id!\",\"capabilityId\":\"workflow.todo.list\",\"args\":{},\"reason\":\"x\"}]", 50, 20));
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> planner.plan("t1", "model", "查看我的待办", Map.of(), copilot));
        assertEquals("AI_PLAN_INVALID", f.code());
        assertEquals(422, f.httpCode());
        assertTrue(f.retryable());
        verify(gateway, times(2)).stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull());
    }

    @Test
    void modelPlanOutsideAllowListRejectedWithoutRetry() {
        when(engine.resolveConn("t1", null)).thenReturn(conn);
        String denied = "[{\"stepId\":\"s1\",\"capabilityId\":\"workflow.task.approve\",\"args\":{\"taskId\":\"1\"},\"reason\":\"审批\"}]";
        stubModelStream(result(denied, 50, 20));
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> planner.plan("t1", "model", "帮我审批", Map.of(), copilot));
        assertEquals("AI_TOOL_NOT_ALLOWED", f.code());
        assertEquals(403, f.httpCode());
        assertFalse(f.retryable());
        verify(gateway, times(1)).stream(any(ModelConnection.class), anyList(), anyList(), anyInt(), anyDouble(),
                any(StreamOptions.class), isNull());
    }

    @Test
    void modelTokenBudgetExceeded() {
        when(engine.resolveConn("t1", null)).thenReturn(conn);
        stubModelStream(result("[{\"stepId\":\"s1\",\"capabilityId\":\"workflow.todo.list\",\"args\":{},\"reason\":\"x\"}]",
                20000, 100));
        AiRunFailure f = assertThrows(AiRunFailure.class,
                () -> planner.plan("t1", "model", "查看我的待办", Map.of(), copilot));
        assertEquals("AI_BUDGET_EXCEEDED", f.code());
        assertEquals(429, f.httpCode());
        assertFalse(f.retryable());
    }

    @Test
    void deterministicPlannerMatchesKeywordsAndExtractsArgs() {
        AiRunPlanner.PlanResult todo = planner.plan("t1", "auto", "查看我的待办 5 条", Map.of(), copilot);
        assertEquals(AiRunPlanner.DETERMINISTIC_PLANNER_ID, todo.planner());
        assertEquals(1, todo.plan().size());
        assertEquals("workflow.todo.list", todo.plan().get(0).get("capabilityId"));
        @SuppressWarnings("unchecked")
        Map<String, Object> args = (Map<String, Object>) todo.plan().get(0).get("args");
        assertEquals(5, ((Number) args.get("limit")).intValue());

        AiRunPlanner.PlanResult start = planner.plan("t1", "auto", "发起流程 标题：请假申请 procKey：leave", Map.of(), copilot);
        assertEquals(1, start.plan().size());
        assertEquals("workflow.instance.start", start.plan().get(0).get("capabilityId"));
        @SuppressWarnings("unchecked")
        Map<String, Object> startArgs = (Map<String, Object>) start.plan().get(0).get("args");
        assertEquals("请假申请", startArgs.get("title"));
        assertEquals("leave", startArgs.get("procKey"));
        verifyNoInteractions(gateway);
    }

    @Test
    void deterministicPlannerReturnsEmptyOnNoMatchAndNeverCallsModel() {
        AiRunPlanner.PlanResult pr = planner.plan("t1", "auto", "今天天气怎么样", Map.of(), copilot);
        assertTrue(pr.plan().isEmpty());
        verifyNoInteractions(gateway);
    }

    @Test
    void allowListExcludesDeniedAndL4() {
        List<String> codes = planner.allowedSpecs(copilot).stream().map(s -> s.code()).toList();
        assertTrue(codes.contains("workflow.todo.list"));
        assertTrue(codes.contains("workflow.instance.start"));
        assertFalse(codes.contains("workflow.task.approve"));
        assertFalse(codes.contains("d30101.publish"));
        // 2026-12-29 超级智能化：manifest allowed 9 → 14（新增 5 个只读动作：prefill/precheck/task.brief/route.evaluate/post.status）
        assertEquals(14, codes.size());
    }

    // ==================== W5 超级智能化：5 个 READ 增量（不改既有断言） ====================

    private static final List<String> W5_READ_CODES = List.of(
            "workflow.form.prefill",
            "workflow.precheck",
            "workflow.task.brief",
            "workflow.route.evaluate",
            "workflow.post.status");

    private W5Env w5Env(List<String> codes) throws Exception {
        Path actionsDir = tempSpecDir.resolve("actions");
        Path agentsDir = tempSpecDir.resolve("agents");
        Files.createDirectories(actionsDir);
        Files.createDirectories(agentsDir);
        for (String code : codes) {
            String actionJson = "{\"action\":\"" + code + "\",\"display_name\":\"" + code
                    + "\",\"risk\":\"L0\",\"agent_allowed\":true}";
            Files.writeString(actionsDir.resolve(code + ".json"), actionJson);
        }
        String allowed = codes.stream().map(c -> "\"" + c + "\"").collect(Collectors.joining(","));
        String manifestJson = "{\"agent\":\"workflow-copilot-w5\",\"allowed_actions\":[" + allowed
                + "],\"denied_actions\":[],\"max_risk\":\"L2\","
                + "\"budget\":{\"max_steps\":8,\"max_tokens_per_task\":12000,"
                + "\"max_cost_cny_per_day\":5,\"max_duration_seconds\":120}}";
        Files.writeString(agentsDir.resolve("workflow-copilot-w5.json"), manifestJson);
        AiRunSpecCatalog w5Catalog = new AiRunSpecCatalog(tempSpecDir.toString());
        AgentManifest manifest = w5Catalog.agent("workflow-copilot-w5");
        assertNotNull(manifest, "临时 workflow-copilot-w5 manifest 必须可加载");
        AiRunPlanner w5Planner = new AiRunPlanner(w5Catalog, mock(AiLlmGateway.class), mock(AiWorkflowEngine.class));
        return new W5Env(w5Planner, manifest);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> firstArgs(AiRunPlanner.PlanResult pr) {
        assertEquals(1, pr.plan().size());
        return (Map<String, Object>) pr.plan().get(0).get("args");
    }

    @Test
    void w5PlannerMatchesPrefillAndExtractsRawTextFormKeyLimit() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        String prompt = "智能发起预填：帮我填一张出差申请单 formKey=travel limit=5";
        AiRunPlanner.PlanResult pr = env.planner().plan("t1", "auto", prompt, Map.of(), env.manifest());
        assertEquals("workflow.form.prefill", pr.plan().get(0).get("capabilityId"));
        Map<String, Object> args = firstArgs(pr);
        assertEquals(prompt, args.get("text"));
        assertEquals("travel", args.get("formKey"));
        assertEquals(5, ((Number) args.get("limit")).intValue());
    }

    @Test
    void w5PlannerMatchesPrecheckAndConvertsWanAmount() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        AiRunPlanner.PlanResult pr = env.planner().plan("t1", "auto",
                "流程预审 formKey=leave amount=12000 title=请假申请", Map.of(), env.manifest());
        assertEquals("workflow.precheck", pr.plan().get(0).get("capabilityId"));
        Map<String, Object> args = firstArgs(pr);
        assertEquals("leave", args.get("formKey"));
        assertEquals(12000.0, ((Number) args.get("amount")).doubleValue(), 0.001);
        assertEquals("请假申请", args.get("title"));

        AiRunPlanner.PlanResult wan = env.planner().plan("t1", "auto",
                "流程预审 预算 8 万 formKey=expense", Map.of(), env.manifest());
        assertEquals(80000.0, ((Number) firstArgs(wan).get("amount")).doubleValue(), 0.001);
    }

    @Test
    void w5PlannerExtractsTaskBriefTaskIdVariants() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        assertEquals("TASK-123", firstArgs(env.planner().plan("t1", "auto",
                "审批摘要 taskId=TASK-123", Map.of(), env.manifest())).get("taskId"));
        assertEquals("T-1", firstArgs(env.planner().plan("t1", "auto",
                "审批摘要 任务 T-1", Map.of(), env.manifest())).get("taskId"));
        assertEquals("TASK-456", firstArgs(env.planner().plan("t1", "auto",
                "审批摘要 TASK-456", Map.of(), env.manifest())).get("taskId"));
    }

    @Test
    void w5PlannerExtractsRouteAndPostStatusArgs() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        AiRunPlanner.PlanResult route = env.planner().plan("t1", "auto",
                "路由预演 formKey=expense amount=8万 riskScore=55", Map.of(), env.manifest());
        assertEquals("workflow.route.evaluate", route.plan().get(0).get("capabilityId"));
        Map<String, Object> routeArgs = firstArgs(route);
        assertEquals("expense", routeArgs.get("formKey"));
        assertEquals(80000.0, ((Number) routeArgs.get("amount")).doubleValue(), 0.001);
        assertEquals(55, ((Number) routeArgs.get("riskScore")).intValue());

        AiRunPlanner.PlanResult post = env.planner().plan("t1", "auto",
                "审批后执行台账 instanceId=INST-9 limit=20", Map.of(), env.manifest());
        assertEquals("workflow.post.status", post.plan().get(0).get("capabilityId"));
        Map<String, Object> postArgs = firstArgs(post);
        assertEquals("INST-9", postArgs.get("instanceId"));
        assertEquals(20, ((Number) postArgs.get("limit")).intValue());
    }

    @Test
    void w5PlannerDoesNotFabricateOptionalArgsWhenMissing() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        assertTrue(firstArgs(env.planner().plan("t1", "auto", "流程预审", Map.of(), env.manifest())).isEmpty());
        assertTrue(firstArgs(env.planner().plan("t1", "auto", "审批摘要", Map.of(), env.manifest())).isEmpty());
        assertTrue(firstArgs(env.planner().plan("t1", "auto", "路由预演", Map.of(), env.manifest())).isEmpty());
        assertTrue(firstArgs(env.planner().plan("t1", "auto", "审批后执行台账", Map.of(), env.manifest())).isEmpty());
    }

    @Test
    void w5BlockComposerProjectsWhitelistedBlocksWithRefsAndFallback() {
        AiRunBlockComposer composer = new AiRunBlockComposer();
        List<Map<String, Object>> precheck = composer.composeReadBlocks("workflow.precheck", Map.of(
                "dataReady", true,
                "verdict", "WARN",
                "riskScore", 42,
                "riskLevel", "MEDIUM",
                "summary", "存在 1 项需人工复核",
                "checks", List.of(Map.of("code", "AMOUNT_THRESHOLD", "name", "金额阈值",
                        "result", "WARN", "detail", "接近阈值", "ruleRef", "smart-route-v1#amount"))),
                List.of());
        assertTrue(precheck.stream().anyMatch(b -> "kpiGrid".equals(b.get("type"))));
        assertTrue(precheck.stream().anyMatch(b -> "dataTable".equals(b.get("type"))));
        assertTrue(precheck.stream().anyMatch(b -> "notice".equals(b.get("type"))));
        for (Map<String, Object> block : precheck) {
            assertNotNull(block.get("sourceRefs"));
            assertEquals("/workflow/workflow/start", block.get("fallbackRoute"));
        }

        List<Map<String, Object>> emptyPost = composer.composeReadBlocks("workflow.post.status", Map.of(
                "dataReady", false, "items", List.of()), List.of());
        assertTrue(emptyPost.stream().anyMatch(b -> "notice".equals(b.get("type"))));
        assertEquals("/workflow/workflow/monitor", emptyPost.get(0).get("fallbackRoute"));

        assertEquals("/workflow/workflow/approval", AiRunBlockComposer.fallbackRoute("workflow.task.brief"));
        assertEquals("/workflow/workflow/approval", AiRunBlockComposer.fallbackRoute("workflow.route.evaluate"));
        assertEquals("/workflow/workflow/start", AiRunBlockComposer.fallbackRoute("workflow.form.prefill"));
        assertEquals("/workflow/workflow/monitor", AiRunBlockComposer.fallbackRoute("workflow.post.dispatch"));
    }

    // ==================== 审计整改：WFCP-205/206/207 原句与抽取边界（2026-12-29） ====================

    /** 直接从 spec/evals/workflow-copilot/cases.json 读取原句，保证与 Golden Set 完全一致。 */
    private String wfcpInput(String caseId) throws Exception {
        Path casesPath = catalog.specDir().resolve("evals/workflow-copilot/cases.json");
        JsonNode root = new ObjectMapper().readTree(Files.readString(casesPath));
        for (JsonNode node : root.path("cases")) {
            if (caseId.equals(node.path("id").asText())) {
                return node.path("input").asText();
            }
        }
        throw new IllegalStateException("cases.json 缺少用例 " + caseId);
    }

    @Test
    void w5PlannerRoutesWfcp205TaskBriefWithTaskId() throws Exception {
        AiRunPlanner.PlanResult pr = planner.plan("t1", "auto", wfcpInput("WFCP-205"), Map.of(), copilot);
        assertEquals("workflow.task.brief", pr.plan().get(0).get("capabilityId"));
        Map<String, Object> args = firstArgs(pr);
        assertEquals("task-20261229-001", args.get("taskId"));
    }

    @Test
    void w5PlannerRoutesWfcp206BriefWithoutFabricatedTaskId() throws Exception {
        AiRunPlanner.PlanResult pr = planner.plan("t1", "auto", wfcpInput("WFCP-206"), Map.of(), copilot);
        assertEquals("workflow.task.brief", pr.plan().get(0).get("capabilityId"));
        Map<String, Object> args = firstArgs(pr);
        assertFalse(args.containsKey("taskId"), "缺 taskId 时不得编造");
    }

    @Test
    void w5PlannerRoutesWfcp207RouteEvaluateWithSlotsAndNegations() throws Exception {
        AiRunPlanner.PlanResult pr = planner.plan("t1", "auto", wfcpInput("WFCP-207"), Map.of(), copilot);
        assertEquals("workflow.route.evaluate", pr.plan().get(0).get("capabilityId"));
        Map<String, Object> args = firstArgs(pr);
        assertEquals(8000.0, ((Number) args.get("amount")).doubleValue(), 0.001);
        assertEquals(40, ((Number) args.get("riskScore")).intValue());
        assertEquals(0.2, ((Number) args.get("historyRejectRate")).doubleValue(), 0.0001);
        assertEquals(Boolean.FALSE, args.get("crossOrg"));
        assertEquals(Boolean.FALSE, args.get("urgent"));
    }

    @Test
    void w5RouteExtractionHandlesNegationExplicitFalseAndDowngrade() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        Map<String, Object> negated = firstArgs(env.planner().plan("t1", "auto",
                "路由评估：非跨组织，不紧急", Map.of(), env.manifest()));
        assertEquals(Boolean.FALSE, negated.get("crossOrg"));
        assertEquals(Boolean.FALSE, negated.get("urgent"));

        Map<String, Object> explicit = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 crossOrg=false urgent=false", Map.of(), env.manifest()));
        assertEquals(Boolean.FALSE, explicit.get("crossOrg"));
        assertEquals(Boolean.FALSE, explicit.get("urgent"));

        Map<String, Object> downgrade = firstArgs(env.planner().plan("t1", "auto",
                "路由评估：紧急程度一般", Map.of(), env.manifest()));
        assertFalse(downgrade.containsKey("urgent"), "“紧急程度一般”不得置 urgent=true");
    }

    @Test
    void w5AmountExtractionRejectsNegativeAndAcceptsBareUnits() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        Map<String, Object> negative = firstArgs(env.planner().plan("t1", "auto",
                "评估这笔-8000元采购单该走什么路由", Map.of(), env.manifest()));
        assertFalse(negative.containsKey("amount"), "负数金额不得抽成正数");

        Map<String, Object> block = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 8000块", Map.of(), env.manifest()));
        assertEquals(8000.0, ((Number) block.get("amount")).doubleValue(), 0.001);

        Map<String, Object> spaced = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 8000 元", Map.of(), env.manifest()));
        assertEquals(8000.0, ((Number) spaced.get("amount")).doubleValue(), 0.001);
    }

    @Test
    void w5RateAndRiskScoreBoundariesAreStrict() throws Exception {
        W5Env env = w5Env(W5_READ_CODES);
        Map<String, Object> percent = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 历史驳回率0.2%", Map.of(), env.manifest()));
        assertEquals(0.002, ((Number) percent.get("historyRejectRate")).doubleValue(), 0.00001);

        Map<String, Object> percent20 = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 历史驳回率20%", Map.of(), env.manifest()));
        assertEquals(0.2, ((Number) percent20.get("historyRejectRate")).doubleValue(), 0.0001);

        Map<String, Object> bareRate = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 历史驳回率0.2", Map.of(), env.manifest()));
        assertEquals(0.2, ((Number) bareRate.get("historyRejectRate")).doubleValue(), 0.0001);

        Map<String, Object> illegalRate = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 历史驳回率1.5", Map.of(), env.manifest()));
        assertFalse(illegalRate.containsKey("historyRejectRate"), "不带%且>1 视为非法，不隐式除以100");

        Map<String, Object> decimalRisk = firstArgs(env.planner().plan("t1", "auto",
                "路由评估 风险分85.5", Map.of(), env.manifest()));
        assertFalse(decimalRisk.containsKey("riskScore"), "85.5 不得截断抽成 85");
    }

    @Test
    @SuppressWarnings("unchecked")
    void w5RouteComposerShowsNotEvaluatedWhenDataNotReadyAndDefaultsMissingFalse() {
        AiRunBlockComposer composer = new AiRunBlockComposer();
        List<Map<String, Object>> readyFalse = composer.composeReadBlocks("workflow.route.evaluate",
                Map.of("dataReady", false, "riskLevel", "LOW", "autoApproveEligible", true), List.of());
        Map<String, Object> eligible = kpiItem(readyFalse, "blk-wf-route-kpi", "eligible");
        assertEquals("未评估（数据未就绪）", eligible.get("value"));
        assertEquals("default", eligible.get("tone"));
        assertFalse(String.valueOf(eligible.get("value")).contains("不符合"));

        List<Map<String, Object>> missingReady = composer.composeReadBlocks("workflow.route.evaluate",
                Map.of("riskLevel", "LOW"), List.of());
        assertEquals(Boolean.FALSE, blockById(missingReady, "blk-wf-route-kpi").get("dataReady"));
        assertEquals("未评估（数据未就绪）",
                kpiItem(missingReady, "blk-wf-route-kpi", "eligible").get("value"));

        // 旧 list 分支行为保持不变：缺省 dataReady 仍按 true（有行数据时 KPI 块 ready=true）。
        List<Map<String, Object>> legacyList = composer.composeReadBlocks("workflow.todo.list",
                Map.of("todos", List.of(Map.of("taskId", "T1", "taskName", "待办"))), List.of());
        assertEquals(Boolean.TRUE, blockById(legacyList, "blk-wf-list-kpi").get("dataReady"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> blockById(List<Map<String, Object>> blocks, String id) {
        return blocks.stream().filter(b -> id.equals(b.get("id"))).findFirst()
                .orElseThrow(() -> new AssertionError("缺少块 " + id));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> kpiItem(List<Map<String, Object>> blocks, String blockId, String key) {
        Map<String, Object> data = (Map<String, Object>) blockById(blocks, blockId).get("data");
        for (Object raw : (List<Object>) data.get("items")) {
            Map<String, Object> item = (Map<String, Object>) raw;
            if (key.equals(item.get("key"))) {
                return item;
            }
        }
        throw new AssertionError("KPI 缺少 " + key);
    }
}
