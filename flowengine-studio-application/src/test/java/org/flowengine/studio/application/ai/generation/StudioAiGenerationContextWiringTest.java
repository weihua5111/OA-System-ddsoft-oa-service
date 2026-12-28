package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.context.ContextProperties;
import org.flowengine.studio.application.ai.context.CostBudgetGuard;
import org.flowengine.studio.application.ai.context.GenerationCache;
import org.flowengine.studio.application.ai.context.GenerationCostTracker;
import org.flowengine.studio.application.ai.context.JsonOutputConstraintAssembler;
import org.flowengine.studio.application.ai.context.PromptVersionRegistry;
import org.flowengine.studio.application.ai.context.StudioContextAssembler;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua STUDIO-AI-13 集成接线验收（全部 fake/内存端口，禁止真实 LLM）：
 * ① 整页生成装配上下文进入版本化 system 提示词 + JSON 输出约束，修复轮保持同一 system prompt；
 * ② 提示词版本/上下文预算/裁剪原因写入 resultSummary.prompt（不落 prompt 原文）；
 * ③ Patch 模式保留完整规则头、装配上下文不注入 nodes 顶层约束、总装配片段不超预算；
 * ④ 日累计成本预算预检降级拦截（COST_BUDGET_EXCEEDED）、成功/失败 run 成本事件上报、WARN/DEGRADED 写入 budget；
 * ⑤ 生成缓存默认关闭行为不变；开启后命中跳过模型调用但仍走严格校验，租户/项目/提示词版本隔离；
 * ⑥ 未装配依赖时回退静态提示词；预算/缓存异常安全降级不影响主流程。
 */
@Tag("local")
class StudioAiGenerationContextWiringTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String VALID_STYLE_OPS = """
            {"baseRevision":3,"ops":[{"op":"style","id":"n_old","style":{"fontSize":18,"color":"#ff0000"}}]}""";

    private GenerationTestSupport.Fixture fixture;
    private ContextProperties properties;
    private StudioContextAssembler assembler;
    private PromptVersionRegistry registry;
    private JsonOutputConstraintAssembler jsonAssembler;
    private GenerationCostTracker tracker;
    private CostBudgetGuard guard;
    private GenerationCache cache;

    @BeforeEach
    void setUp() {
        fixture = new GenerationTestSupport.Fixture();
        properties = new ContextProperties();
        assembler = new StudioContextAssembler(properties);
        registry = new PromptVersionRegistry(properties);
        jsonAssembler = new JsonOutputConstraintAssembler(registry);
        tracker = new GenerationCostTracker(properties);
        guard = new CostBudgetGuard(properties);
        cache = new GenerationCache(properties);
        wire(fixture.service, assembler, registry, jsonAssembler, tracker, guard, cache);
    }

    private static void wire(StudioAiGenerationApplicationService service,
                             StudioContextAssembler contextAssembler,
                             PromptVersionRegistry promptVersionRegistry,
                             JsonOutputConstraintAssembler constraintAssembler,
                             GenerationCostTracker costTracker,
                             CostBudgetGuard costBudgetGuard,
                             GenerationCache generationCache) {
        service.bindContextAssembler(contextAssembler);
        service.bindPromptVersionRegistry(promptVersionRegistry);
        service.bindJsonOutputConstraintAssembler(constraintAssembler);
        service.bindCostTracking(costTracker, costBudgetGuard);
        service.bindGenerationCache(generationCache);
    }

    @Test
    void fullPageUsesVersionedContextSystemPromptWithinBudgetAndRecordsMetadata() throws Exception {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = fullPageCommand("做一个订单数据表格页面，含筛选和按钮",
                "{\"nodeIds\":[\"n_old\"]}", "{}");

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(1, fixture.modelPort.requests.size());
        String systemPrompt = fixture.modelPort.requests.get(0).systemPrompt();
        assertTrue(systemPrompt.contains("你是 Studio 页面结构生成器。"), systemPrompt);
        assertTrue(systemPrompt.contains("Catalog 紧凑索引"), systemPrompt);
        assertTrue(systemPrompt.contains("Catalog 命中详情"), systemPrompt);
        assertTrue(systemPrompt.contains("设计系统"), systemPrompt);
        assertTrue(systemPrompt.contains("页面上下文摘要"), systemPrompt);
        assertTrue(systemPrompt.contains("旧节点"), "页面摘要应来自当前页面快照 content: " + systemPrompt);
        assertTrue(systemPrompt.contains("Block 模板摘要"), systemPrompt);
        assertTrue(systemPrompt.contains("节点数不超过 80"), systemPrompt);
        assertTrue(systemPrompt.contains("输出 JSON 约束（必须严格遵守）"), systemPrompt);
        assertTrue(systemPrompt.contains("顶层唯一字段为 \"nodes\""), systemPrompt);
        assertEquals(1, occurrences(systemPrompt, "输出 JSON 约束（必须严格遵守）"),
                "JSON 约束模板只应注入一次（不重复拼接）");
        assertFalse(systemPrompt.contains("{{catalogIndex}}"), systemPrompt);
        assertFalse(systemPrompt.contains("{{jsonConstraint}}"), systemPrompt);

        JsonNode summary = summaryJson(result);
        JsonNode prompt = summary.path("prompt");
        assertEquals(registry.revisionTag(), prompt.path("revisionTag").asText());
        assertFalse(prompt.path("fallbackStatic").asBoolean(true));
        assertEquals("versioned+context", prompt.path("systemPromptSource").asText());
        assertTrue(prompt.path("jsonConstraintInjected").asBoolean(false));
        assertTrue(prompt.path("systemTemplateUsed").asBoolean(false));
        assertEquals("studio.generation.system", prompt.path("templates").path("system").path("id").asText());
        assertEquals("v1", prompt.path("templates").path("system").path("version").asText());
        assertEquals(8, prompt.path("templates").path("system").path("shortSha").asText().length());
        assertEquals("studio.generation.user", prompt.path("templates").path("user").path("id").asText());
        assertEquals("studio.generation.repair", prompt.path("templates").path("repair").path("id").asText());
        assertEquals("studio.generation.json-constraint",
                prompt.path("templates").path("jsonConstraint").path("id").asText());
        assertEquals("studio.generation.json-constraint",
                prompt.path("appliedJsonConstraint").path("id").asText());
        JsonNode context = prompt.path("context");
        assertTrue(context.path("totalChars").asInt() > 0);
        assertEquals(12000, context.path("totalBudgetChars").asInt());
        assertTrue(context.path("withinBudget").asBoolean(false));
        assertEquals((context.path("totalChars").asInt() + 3) / 4, context.path("estimatedTokens").asInt());
        assertTrue(context.path("trims").isArray());
        assertFalse(summary.has("budget"), "默认预算内不应写 budget 字段");
        assertFalse(summary.has("cacheHit"), "缓存未开启时不应写 cacheHit 字段");
        String summaryText = result.run().getResultSummaryJson();
        assertFalse(summaryText.contains("你是 Studio 页面结构生成器"), "摘要不得落完整 prompt 原文");
        assertFalse(summaryText.contains("做一个订单数据表格页面"), "摘要不得落用户需求原文");
        assertNotNull(result.run().getResultSummaryJson());
        assertTrue(events.stream().anyMatch(e -> e.type() == GenerationEventType.DONE));
    }

    @Test
    void tightContextBudgetTrimsAndRecordsTrimReasonsInSummary() throws Exception {
        ContextProperties tight = new ContextProperties();
        tight.setTotalBudgetChars(500);
        StudioContextAssembler tightAssembler = new StudioContextAssembler(tight);
        PromptVersionRegistry tightRegistry = new PromptVersionRegistry(tight);
        wire(fixture.service, tightAssembler, tightRegistry, new JsonOutputConstraintAssembler(tightRegistry),
                new GenerationCostTracker(tight), new CostBudgetGuard(tight), new GenerationCache(tight));
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = fixture.service.run(
                fullPageCommand("展示订单数据表格与图表", "{}", "{}"), new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        JsonNode context = summaryJson(result).path("prompt").path("context");
        assertEquals(500, context.path("totalBudgetChars").asInt());
        assertTrue(context.path("totalChars").asInt() <= 500);
        assertTrue(context.path("withinBudget").asBoolean(false));
        assertTrue(context.path("trimCount").asInt() > 0, "紧预算必须记录裁剪: " + context);
        JsonNode trims = context.path("trims");
        assertTrue(trims.isArray() && trims.size() > 0);
        boolean hasReason = false;
        for (JsonNode trim : trims) {
            assertFalse(trim.path("section").asText().isBlank());
            assertFalse(trim.path("reason").asText().isBlank());
            hasReason = true;
        }
        assertTrue(hasReason);
        String systemPrompt = fixture.modelPort.requests.get(0).systemPrompt();
        assertFalse(systemPrompt.contains("{{"), "版本化模板占位符应全部填充");
    }

    @Test
    void repairRoundKeepsSameSystemPromptWithContextAndJsonConstraint() {
        fixture.modelPort.then("not-json").then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(1, result.run().getRepairCount().intValue());
        assertEquals(2, fixture.modelPort.requests.size());
        String generatePrompt = fixture.modelPort.requests.get(0).systemPrompt();
        String repairPrompt = fixture.modelPort.requests.get(1).systemPrompt();
        assertEquals(generatePrompt, repairPrompt, "修复轮必须保持同一 system prompt");
        assertTrue(repairPrompt.contains("输出 JSON 约束（必须严格遵守）"));
        assertTrue(repairPrompt.contains("Catalog 紧凑索引"));
        assertTrue(fixture.modelPort.requests.get(1).userPrompt().contains("校验错误"));
    }

    @Test
    void patchModeKeepsRulesAndDoesNotInjectNodesConstraint() throws Exception {
        stubPatchDraft(777L);
        fixture.modelPort.then("{\"ops\":[{\"op\":\"replace\",\"id\":\"n_old\"}]}").then(VALID_STYLE_OPS);

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-wire-patch", 3, "{}", "把字号调大"),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(1, result.run().getRepairCount().intValue());
        assertEquals(2, fixture.modelPort.requests.size());
        String systemPrompt = fixture.modelPort.requests.get(0).systemPrompt();
        assertTrue(systemPrompt.contains("你是 Studio 页面元素级补丁生成器"), systemPrompt);
        assertTrue(systemPrompt.contains("严禁输出 nodes/pages/components"), systemPrompt);
        assertTrue(systemPrompt.contains("ops 字段白名单"), systemPrompt);
        assertTrue(systemPrompt.contains("- add: op,id,type,parentId?"), systemPrompt);
        assertTrue(systemPrompt.contains("选区作用域：只允许修改选中节点及其子孙节点"), systemPrompt);
        assertTrue(systemPrompt.contains("使用规则：type 必须取自上面的 Catalog generatable=true 类型"),
                systemPrompt);
        assertTrue(systemPrompt.contains("禁止输出 HTML、脚本、事件属性、外链脚本或 javascript: 内容"), systemPrompt);
        assertTrue(systemPrompt.contains("上下文装配（Catalog 索引/命中详情/设计系统/页面摘要/Block"), systemPrompt);
        assertFalse(systemPrompt.contains("顶层唯一字段为 \"nodes\""), "Patch 模式不得注入 nodes 顶层 JSON 约束");
        assertFalse(systemPrompt.contains("输出 JSON 约束（必须严格遵守）"), "Patch 模式不得注入 JSON 约束模板");
        assertFalse(systemPrompt.contains("{{"), "上下文片段不应含未填充占位符");
        assertEquals(systemPrompt, fixture.modelPort.requests.get(1).systemPrompt(),
                "Patch 修复轮必须保持同一 system prompt");
        assertTrue(fixture.modelPort.requests.get(1).userPrompt().contains("PATCH_OP_UNSUPPORTED"));

        // Patch 用户提示词仍走 SessionContextAssembler 既有路径（AI-10 行为不变）
        String userPrompt = fixture.modelPort.requests.get(0).userPrompt();
        assertTrue(userPrompt.contains("模式：多轮元素级编辑"), userPrompt);
        assertTrue(userPrompt.contains("页面 revision（baseRevision）：3"), userPrompt);
        assertTrue(userPrompt.contains("页面摘要（节点数=1"), userPrompt);
        assertTrue(userPrompt.contains("[n_old]"), userPrompt);

        JsonNode summary = summaryJson(result);
        JsonNode prompt = summary.path("prompt");
        assertFalse(prompt.path("jsonConstraintInjected").asBoolean(true));
        assertFalse(prompt.path("fallbackStatic").asBoolean(true));
        assertEquals("patch-rules+context", prompt.path("systemPromptSource").asText());
        JsonNode context = prompt.path("context");
        assertTrue(context.path("withinBudget").asBoolean(false));
        assertTrue(context.path("totalChars").asInt() <= context.path("totalBudgetChars").asInt());
        assertEquals(12000, context.path("totalBudgetChars").asInt());
        assertEquals("patch", summary.path("mode").asText());
    }

    @Test
    void budgetPrecheckBlocksModelCallWithCostBudgetExceeded() throws Exception {
        ContextProperties tight = new ContextProperties();
        tight.setDailyTokenBudget(5L);
        GenerationCostTracker budgetTracker = new GenerationCostTracker(tight);
        CostBudgetGuard budgetGuard = new CostBudgetGuard(tight);
        wire(fixture.service, assembler, registry, jsonAssembler, budgetTracker, budgetGuard, cache);
        budgetTracker.record(GenerationTestSupport.TENANT, GenerationTestSupport.PROJECT_ID, "prior-run",
                "mock:model-a", "SUCCEEDED", 100, 0, 1);
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.EDIT_PAGE,
                GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID, "session-1", null,
                "mock:model-a", "做一个订单列表页面", "{}", "{}", 1024, null, null, 5000L);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("COST_BUDGET_EXCEEDED", result.errorCode());
        assertNull(result.draftId());
        assertTrue(fixture.modelPort.requests.isEmpty(), "预算降级时不得调用模型");
        assertTrue(fixture.pagePortCalls.isEmpty(), "预算预检应在页面加载前拦截");
        verify(fixture.draftService, never()).createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any());
        List<String> names = events.stream().map(GenerationEvent::name).toList();
        assertEquals(List.of("run_started", "error", "done"), names);
        assertEquals("COST_BUDGET_EXCEEDED", events.get(1).data().get("code"));
        assertEquals(false, events.get(1).data().get("retryable"));
        assertEquals("FAILED", events.get(2).data().get("status"));

        JsonNode budget = summaryJson(result).path("budget");
        assertEquals("DEGRADED", budget.path("level").asText());
        assertTrue(budget.path("degrade").asBoolean(false));
        assertTrue(budget.path("alert").asBoolean(false));
        assertTrue(budget.path("reasons").toString().contains("DAILY_TOKEN_BUDGET_EXCEEDED"),
                budget.path("reasons").toString());
        assertEquals(100L, budget.path("totalTokens").asLong());
        assertEquals(5L, budget.path("tokenBudget").asLong());
        assertEquals(0.0d, budget.path("estimatedCostUsd").asDouble(-1d));
        assertEquals(10.0d, budget.path("costBudgetUsd").asDouble(-1d));

        // 失败 run 也尽力记录成本事件（0 token + FAILED），不污染主流程
        List<GenerationCostTracker.CostEvent> costEvents = budgetTracker.events();
        assertEquals(2, costEvents.size());
        GenerationCostTracker.CostEvent blocked = costEvents.get(1);
        assertEquals(result.runId(), blocked.runId());
        assertEquals("FAILED", blocked.status());
        assertEquals(0, blocked.promptTokens());
        assertEquals(0, blocked.completionTokens());
        assertEquals("mock:model-a", blocked.modelKey());
    }

    @Test
    void successfulRunWritesDegradedBudgetAndRecordsCostEvent() throws Exception {
        ContextProperties tight = new ContextProperties();
        tight.setRunTokenBudget(10L);
        GenerationCostTracker budgetTracker = new GenerationCostTracker(tight);
        CostBudgetGuard budgetGuard = new CostBudgetGuard(tight);
        wire(fixture.service, assembler, registry, jsonAssembler, budgetTracker, budgetGuard, cache);
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(555L, result.draftId(), "单 run 超预算采用降级标注，不因超预算回滚已生成草稿");
        JsonNode budget = summaryJson(result).path("budget");
        assertEquals("DEGRADED", budget.path("level").asText());
        assertTrue(budget.path("degrade").asBoolean(false));
        assertTrue(budget.path("alert").asBoolean(false));
        assertTrue(budget.path("reasons").toString().contains("RUN_TOKEN_BUDGET_EXCEEDED"),
                budget.path("reasons").toString());

        List<GenerationCostTracker.CostEvent> costEvents = budgetTracker.events();
        assertEquals(1, costEvents.size());
        GenerationCostTracker.CostEvent event = costEvents.get(0);
        assertEquals(GenerationTestSupport.TENANT, event.tenantId());
        assertEquals(GenerationTestSupport.PROJECT_ID, event.projectId());
        assertEquals(result.runId(), event.runId());
        assertEquals("mock:model-a", event.modelKey());
        assertEquals("SUCCEEDED", event.status());
        assertEquals(30, event.promptTokens());
        assertEquals(40, event.completionTokens());
        assertTrue(event.latencyMs() != null && event.latencyMs() >= 0);
    }

    @Test
    void dailyWarnBudgetIsReportedInSummaryWithoutBlocking() throws Exception {
        ContextProperties props = new ContextProperties();
        props.setDailyTokenBudget(200L);
        GenerationCostTracker budgetTracker = new GenerationCostTracker(props);
        CostBudgetGuard budgetGuard = new CostBudgetGuard(props);
        wire(fixture.service, assembler, registry, jsonAssembler, budgetTracker, budgetGuard, cache);
        budgetTracker.record(GenerationTestSupport.TENANT, GenerationTestSupport.PROJECT_ID, "prior-run",
                "mock:model-a", "SUCCEEDED", 180, 0, 1);
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        JsonNode budget = summaryJson(result).path("budget");
        assertEquals("WARN", budget.path("level").asText());
        assertFalse(budget.path("degrade").asBoolean(true));
        assertTrue(budget.path("alert").asBoolean(false));
        assertTrue(budget.path("reasons").toString().contains("DAILY_TOKEN_BUDGET_WARN"),
                budget.path("reasons").toString());
        assertEquals(200L, budget.path("tokenBudget").asLong());
        assertEquals(2, budgetTracker.events().size());
    }

    @Test
    void failedRunAlsoRecordsCostEventBestEffort() {
        fixture.modelPort.then("not-json");

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("VALIDATION_FAILED", result.errorCode());
        List<GenerationCostTracker.CostEvent> costEvents = tracker.events();
        assertEquals(1, costEvents.size());
        GenerationCostTracker.CostEvent event = costEvents.get(0);
        assertEquals(result.runId(), event.runId());
        assertEquals("FAILED", event.status());
        assertEquals("mock:model-a", event.modelKey());
        assertEquals(90, event.promptTokens());
        assertEquals(120, event.completionTokens());
    }

    @Test
    void cacheDisabledKeepsBehaviorUnchanged() throws Exception {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult first = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });
        GenerationRunResult second = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, first.status());
        assertEquals(GenerationStatus.SUCCEEDED, second.status());
        assertEquals(2, fixture.modelPort.requests.size(), "缓存默认关闭时每次 run 都调用模型");
        assertFalse(summaryJson(first).has("cacheHit"));
        assertFalse(summaryJson(second).has("cacheHit"));
    }

    @Test
    void cacheEnabledHitSkipsModelButStillValidatesAndIsolatesScopes() throws Exception {
        GenerationCache enabled = new GenerationCache(true, 120L, 256, Clock.systemUTC());
        fixture.service.bindGenerationCache(enabled);
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult first = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });
        List<GenerationEvent> secondEvents = new ArrayList<>();
        GenerationRunResult second = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), secondEvents::add);

        assertEquals(GenerationStatus.SUCCEEDED, first.status());
        assertEquals(GenerationStatus.SUCCEEDED, second.status());
        assertEquals(1, fixture.modelPort.requests.size(), "缓存命中应跳过模型调用");
        assertFalse(summaryJson(first).path("cacheHit").asBoolean(true));
        assertTrue(summaryJson(second).path("cacheHit").asBoolean(false));
        assertEquals(0, second.run().getPromptTokens().intValue(), "缓存命中不得虚增 token");
        assertEquals(0, second.run().getCompletionTokens().intValue());
        List<String> secondNames = secondEvents.stream().map(GenerationEvent::name).toList();
        assertTrue(secondNames.contains("validation"), "缓存命中仍必须走严格校验: " + secondNames);
        assertTrue(secondNames.contains("section"));
        assertTrue(secondNames.contains("draft"));
        assertEquals(1, enabled.size());

        // 租户隔离：不同租户相同页面/指令/版本不得命中
        GenerationRunCommand otherTenant = new GenerationRunCommand("000001", GenerationTestSupport.USER_ID, false,
                GenerationIntent.EDIT_PAGE, GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID,
                "session-1", null, null, "做一个订单列表页面", "{}", "{}", 1024, null, null, 5000L);
        GenerationRunResult tenantMiss = fixture.service.run(otherTenant, new GenerationCancelToken(), e -> { });
        assertEquals(GenerationStatus.SUCCEEDED, tenantMiss.status());
        assertEquals(2, fixture.modelPort.requests.size(), "不同租户不得复用缓存结果");
        assertFalse(summaryJson(tenantMiss).path("cacheHit").asBoolean(true));

        // 项目隔离：同一租户不同 projectId（新建页面目标）不得命中
        GenerationRunCommand projectOne = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE, 7L, null,
                "session-new", null, null, "新建订单页面", "{}", "{}", 1024, null, null, 5000L,
                "NEW_PAGE", null, null, null, null);
        GenerationRunCommand projectTwo = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE, 8L, null,
                "session-new", null, null, "新建订单页面", "{}", "{}", 1024, null, null, 5000L,
                "NEW_PAGE", null, null, null, null);
        GenerationRunResult p1 = fixture.service.run(projectOne, new GenerationCancelToken(), e -> { });
        int requestsAfterProjectOne = fixture.modelPort.requests.size();
        GenerationRunResult p2 = fixture.service.run(projectTwo, new GenerationCancelToken(), e -> { });
        assertEquals(GenerationStatus.SUCCEEDED, p1.status());
        assertEquals(GenerationStatus.SUCCEEDED, p2.status());
        assertEquals(requestsAfterProjectOne + 1, fixture.modelPort.requests.size(),
                "不同项目不得复用缓存结果");
        assertFalse(summaryJson(p2).path("cacheHit").asBoolean(true));

        // 提示词版本隔离：revisionTag 不同不得命中
        PromptVersionRegistry otherTagRegistry = new PromptVersionRegistry(properties) {
            @Override
            public String revisionTag() {
                return "v1@othertag0000";
            }
        };
        fixture.service.bindPromptVersionRegistry(otherTagRegistry);
        int requestsBeforeVersion = fixture.modelPort.requests.size();
        GenerationRunResult versionMiss = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });
        assertEquals(GenerationStatus.SUCCEEDED, versionMiss.status());
        assertEquals(requestsBeforeVersion + 1, fixture.modelPort.requests.size(),
                "提示词版本不同不得复用缓存结果");
        assertEquals("v1@othertag0000", summaryJson(versionMiss).path("prompt").path("revisionTag").asText());
    }

    @Test
    void cacheHitStillRunsStrictValidationAndRepairsInvalidPayload() throws Exception {
        GenerationCache invalidHitCache = new GenerationCache(true, 120L, 16, Clock.systemUTC()) {
            @Override
            public Optional<CachedGeneration> get(String tenantId, Long projectId, String pageSummary,
                                                  String instruction, String promptVersionTag) {
                Instant now = Instant.now();
                return Optional.of(new CachedGeneration("cached-key", tenantId, projectId, promptVersionTag,
                        "not-json", now, now.plusSeconds(120L)));
            }
        };
        fixture.service.bindGenerationCache(invalidHitCache);
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(1, result.run().getRepairCount().intValue(), "缓存载荷非法必须进入修复轮而非绕过校验");
        assertEquals(1, fixture.modelPort.requests.size(), "仅修复轮调用模型，首轮生成由缓存命中跳过");
        assertTrue(summaryJson(result).path("cacheHit").asBoolean(false));
        assertTrue(fixture.modelPort.requests.get(0).userPrompt().contains("校验错误"));
    }

    @Test
    void cacheAndBudgetExceptionsDoNotBreakGeneration() throws Exception {
        GenerationCache failingCache = new GenerationCache(true, 120L, 16, Clock.systemUTC()) {
            @Override
            public Optional<CachedGeneration> get(String tenantId, Long projectId, String pageSummary,
                                                  String instruction, String promptVersionTag) {
                throw new IllegalStateException("cache get boom");
            }

            @Override
            public void put(String tenantId, Long projectId, String pageSummary, String instruction,
                            String promptVersionTag, String payload) {
                throw new IllegalStateException("cache put boom");
            }
        };
        GenerationCostTracker failingTracker = new GenerationCostTracker(properties) {
            @Override
            public CostReport summarizeEvents(String tenantId, Instant from, Instant to) {
                throw new IllegalStateException("summarize boom");
            }

            @Override
            public CostEvent record(String tenantId, Long projectId, String runId, String modelKey,
                                    String status, int promptTokens, int completionTokens, Integer latencyMs) {
                throw new IllegalStateException("record boom");
            }
        };
        CostBudgetGuard failingGuard = new CostBudgetGuard(properties) {
            @Override
            public BudgetDecision evaluateDaily(GenerationCostTracker.CostReport report) {
                throw new IllegalStateException("daily boom");
            }

            @Override
            public BudgetDecision evaluateCombined(GenerationCostTracker.CostReport daily, int promptTokens,
                                                   int completionTokens, double runCostUsd) {
                throw new IllegalStateException("combined boom");
            }
        };
        wire(fixture.service, assembler, registry, jsonAssembler, failingTracker, failingGuard, failingCache);
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(1, fixture.modelPort.requests.size());
        assertNotNull(result.draftId());
        assertFalse(summaryJson(result).has("budget"));
    }

    @Test
    void unwiredServiceFallsBackToStaticPromptWithTraceMetadata() throws Exception {
        GenerationTestSupport.Fixture plain = new GenerationTestSupport.Fixture();
        plain.modelPort.then(GenerationTestSupport.VALID_CONTENT);

        GenerationRunResult result = plain.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(GenerationPromptBuilder.systemPrompt(),
                plain.modelPort.requests.get(0).systemPrompt(), "未装配依赖时保持既有静态 systemPrompt");
        JsonNode summary = summaryJson(result);
        JsonNode prompt = summary.path("prompt");
        assertTrue(prompt.path("fallbackStatic").asBoolean(false));
        assertEquals("static", prompt.path("systemPromptSource").asText());
        assertFalse(prompt.has("revisionTag"));
        assertFalse(prompt.has("context"));
        assertFalse(summary.has("budget"));
        assertFalse(summary.has("cacheHit"));
    }

    private static JsonNode summaryJson(GenerationRunResult result) throws Exception {
        StudioAiGeneration run = result.run();
        assertNotNull(run.getResultSummaryJson());
        return JSON.readTree(run.getResultSummaryJson());
    }

    private static int occurrences(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    private static GenerationRunCommand fullPageCommand(String prompt, String selectionContext, String pageContext) {
        return new GenerationRunCommand(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID, false,
                GenerationIntent.EDIT_PAGE, GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID,
                "session-1", null, null, prompt, pageContext, selectionContext, 1024, null, null, 5000L);
    }

    private static GenerationRunCommand patchCommand(String sessionId, Integer baseRevision,
                                                     String selectionContext, String prompt) {
        return new GenerationRunCommand(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID, false,
                GenerationIntent.EDIT_PAGE, GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID,
                sessionId, null, null, prompt, "{}", selectionContext, 1024, null, null, 30_000L,
                null, null, null, null, null, baseRevision);
    }

    private void stubPatchDraft(long draftId) {
        when(fixture.draftService.createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any(),
                any())).thenAnswer(inv -> new StudioAiDraft()
                .setId(draftId)
                .setProjectId(GenerationTestSupport.PROJECT_ID)
                .setPageId(inv.getArgument(3))
                .setBaseRevision(inv.getArgument(4))
                .setStatus("DRAFT")
                .setPreviewJson("{\"mode\":\"patch\",\"pageId\":11,\"baseRevision\":3,\"added\":0,\"updated\":1,"
                        + "\"removed\":0,\"upserts\":[{\"id\":\"n_old\"}],\"deletes\":[],\"changes\":[]}")
                .setResultJson("{}")
                .setCreateTime(LocalDateTime.now()));
    }
}
