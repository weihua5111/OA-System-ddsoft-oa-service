package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.patch.PatchDraftPayload;
import org.flowengine.studio.application.ai.patch.RevisionConflictException;
import org.flowengine.studio.application.ai.session.SessionContextAssembler;
import org.flowengine.studio.application.ai.session.StudioAiSessionApplicationService;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.flowengine.studio.domain.ai.session.StudioAiSessionRepository;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.integration.WorkAiModelGatewayAdapter;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.workai.infrastructure.ai.OpenAiCompatibleLlmGateway;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRateLimiter;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRetryExecutor;
import org.flowengine.workai.infrastructure.ai.gateway.LlmProtocolRegistry;
import org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/**
 * 20261227-chenweihua（STUDIO-AI-10）多轮元素级编辑真实模型评测 runner。
 *
 * <p>放在 evidence 目录，不进入仓库测试集；形态对齐 STUDIO-AI-07/21/22 的评测 runner：
 * <ul>
 *   <li>真实 {@link ModelGatewayStudioGenerationModelAdapter} + 真实 OpenAiCompatibleLlmGateway +
 *       WorkAiModelGatewayAdapter（ModelGateway chat 能力位），单 ACTIVE 端点由环境变量
 *       WORKAI_AI_MODEL / WORKAI_AI_BASE_URL 构造；密钥只经 env://WORKAI_AI_API_KEY 解析，绝不打印/落盘；</li>
 *   <li>调用真实 {@link StudioAiGenerationApplicationService} 多轮 patch 流水线（baseRevision + pageId）：
 *       真实系统提示词/用户提示词（PageSummaryBuilder 摘要 + 历史轮次上下文）、StudioPatchParser、
 *       StudioPatchEngine（按元素 id 应用 + Catalog/图校验）、修复轮、会话应用服务；</li>
 *   <li>草稿服务用同冲突语义的本地替身：按 expectedBaseRevision 校验，返回 draft（不写 DB/Action Gateway）；
 *       成功后由 runner 把补丁 upserts/deletes 应用到本地页面并把 revision+1，模拟「用户应用草稿」后继续下一轮；</li>
 *   <li>6 个场景：3 轮真实编辑（含选区作用域）→ 删除节点 → 过期 baseRevision 冲突安全拒绝 → 刷新后用新
 *       revision 继续编辑；逐场景记录检查项、真实 token、修复轮、模型调用次数与结果状态；</li>
 *   <li>不修改任何阈值、不伪造数据；真实模型不可用/调用失败如实记录为场景失败并保留错误码。</li>
 * </ul>
 */
public class MultiTurnEvalRunner {

    private static final ObjectMapper M = new ObjectMapper();
    private static final ObjectMapper PRETTY = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private static final String TENANT = "000000";
    private static final Long USER_ID = 1001L;
    private static final Long PROJECT_ID = 7L;
    private static final Long PAGE_ID = 11L;
    private static final String SESSION_ID = "s-ai10-eval-001";
    private static final String EVIDENCE_DIR = "D:\\dev\\ddsoft-oa-service\\evidence\\STUDIO-AI-10";
    private static final String DEFAULT_BASE_URL = "https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1";
    private static final int INITIAL_REVISION = 3;

    /** 初始页面内容：4 个节点，其中标题带 events 与未授权 props（用于验证摘要器不泄露）。 */
    private static final String INITIAL_PAGE = """
            {"nodes":[
              {"id":"n_root","type":"frame","name":"订单卡片","left":0,"top":0,"width":560,"height":260,
               "rotate":0,"style":{},"props":{}},
              {"id":"n_title","type":"text","parentId":"n_root","name":"标题","left":24,"top":20,"width":300,
               "height":32,"rotate":0,"style":{"fontSize":18,"color":"#111827"},
               "props":{"text":"订单管理","dataSource":"ds_orders_secret"},
               "events":[{"type":"onClick","handler":"openSecretPanel()"}]},
              {"id":"n_desc","type":"text","parentId":"n_root","name":"描述","left":24,"top":60,"width":420,
               "height":24,"rotate":0,"style":{"fontSize":14,"color":"#6b7280"},
               "props":{"text":"查看并处理所有订单"}},
              {"id":"n_btn","type":"button","parentId":"n_root","name":"按钮","left":24,"top":110,"width":120,
               "height":36,"rotate":0,"style":{"color":"#ffffff"},"props":{"text":"新建订单"}}
            ]}""";

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("WORKAI_AI_API_KEY");
        String model = System.getenv("WORKAI_AI_MODEL");
        String baseUrl = System.getenv("WORKAI_AI_BASE_URL");
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = DEFAULT_BASE_URL;
        }
        Path outDir = Path.of(EVIDENCE_DIR);
        Files.createDirectories(outDir);
        Path resultFile = outDir.resolve("eval-results.json");
        if (apiKey == null || apiKey.isBlank() || model == null || model.isBlank()) {
            log("status=BLOCKED reason=WORKAI_AI_API_KEY_OR_MODEL_MISSING");
            Map<String, Object> blocked = new LinkedHashMap<>();
            blocked.put("schemaVersion", "studio.ai.multi-turn.eval/v1");
            blocked.put("taskId", "STUDIO-AI-10");
            blocked.put("status", "BLOCKED");
            blocked.put("reason", "WORKAI_AI_API_KEY 或 WORKAI_AI_MODEL 未配置（禁止 fake 冒充真实评测）");
            blocked.put("generatedAt", OffsetDateTime.now().toString());
            Files.writeString(resultFile, PRETTY.writeValueAsString(blocked), StandardCharsets.UTF_8);
            System.exit(2);
            return;
        }
        log("status=START keyPresent=true model=" + model + " (key value never printed or written)");

        // ---------------- 真实模型网关栈（chat 能力位，仅挂载 1 个 ACTIVE 端点） ----------------
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        OpenAiCompatibleProtocol protocol = new OpenAiCompatibleProtocol(props);
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(protocol));
        GatewayRateLimiter rateLimiter = new GatewayRateLimiter(props);
        GatewayRetryExecutor retryExecutor = GatewayRetryExecutor.from(props);
        ResilientModelClient client = new ResilientModelClient(registry, rateLimiter, retryExecutor);
        OpenAiCompatibleLlmGateway gateway = new OpenAiCompatibleLlmGateway(client, props);
        WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter(gateway);
        String endpointCode = "chat-primary-" + model;
        SysModelEndpoint endpoint = endpoint(1L, endpointCode, model, "[\"chat\"]", 100, baseUrl);
        AtomicReference<List<SysModelEndpoint>> endpointRef = new AtomicReference<>(List.of(endpoint));
        SysModelEndpointMapper endpointMapper = mapperProxy(SysModelEndpointMapper.class, endpointRef);
        ModelGatewayStudioGenerationModelAdapter realPort =
                new ModelGatewayStudioGenerationModelAdapter(adapter, endpointMapper);
        RecordingModelPort modelPort = new RecordingModelPort(realPort);

        // ---------------- 内存版本状态与页面快照（每轮成功应用后 revision+1） ----------------
        final int[] revision = {INITIAL_REVISION};
        final String[] content = {INITIAL_PAGE};
        StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) ->
                Optional.of(new StudioGenerationPagePort.PageSnapshot(pageId, PROJECT_ID, revision[0], content[0]));

        InMemoryGenerationRepository generationRepository = new InMemoryGenerationRepository();
        InMemorySessionRepository sessionRepository = new InMemorySessionRepository();
        StudioAiSessionApplicationService sessionService = new StudioAiSessionApplicationService(sessionRepository);
        List<PatchDraftPayload> payloadLog = new ArrayList<>();
        AtomicLong draftSeq = new AtomicLong(4000);
        StudioAiDraftApplicationService draftService = new StudioAiDraftApplicationService(null, null, null, null) {
            @Override
            public StudioAiDraft createPatchDraft(String tenantId, Long userId, boolean admin, Long pageId,
                                                  Integer expectedBaseRevision, String providerId, String prompt,
                                                  PatchDraftPayload payload) {
                if (expectedBaseRevision == null || expectedBaseRevision != revision[0]) {
                    throw new RevisionConflictException("页面已被其他会话修改（当前 revision=" + revision[0]
                            + "，请求 baseRevision=" + expectedBaseRevision + "），请刷新后重试");
                }
                long id = draftSeq.incrementAndGet();
                payloadLog.add(payload);
                return new StudioAiDraft()
                        .setId(id)
                        .setProjectId(PROJECT_ID)
                        .setPageId(pageId)
                        .setTargetType("PAGE_PATCH")
                        .setBaseRevision(expectedBaseRevision)
                        .setStatus("DRAFT")
                        .setPreviewJson("{\"mode\":\"patch\",\"pageId\":" + pageId
                                + ",\"baseRevision\":" + expectedBaseRevision + ",\"draftId\":" + id + "}")
                        .setResultJson("{}")
                        .setCreateTime(LocalDateTime.now());
            }
        };
        StudioAiGenerationApplicationService service = new StudioAiGenerationApplicationService(
                generationRepository, modelPort, new DefaultGenerationValidatorAdapter(), pagePort, draftService,
                record -> { }, new GenerationRunRegistry());
        service.bindSessionService(sessionService);
        Runner runner = new Runner(service, modelPort, payloadLog, sessionRepository, revision, content);

        // ---------------- 多轮场景执行 ----------------
        List<Map<String, Object>> scenarios = new ArrayList<>();

        // 场景 1：整页（无选区）修改标题文本/字号/颜色（style + props）
        TurnOutcome t1 = runner.run("turn-1-edit-title", "把标题节点的文本改成「订单列表」，字号改成 22，文字颜色改成 #2563eb。",
                "{}", null);
        List<Map<String, Object>> c1 = new ArrayList<>();
        check(c1, "runSucceeded", t1.result().succeeded(), t1.result().errorCode());
        check(c1, "draftCreated", t1.payload() != null, "draftId=" + t1.result().draftId());
        check(c1, "updatedOnlyTitle", t1.payload() != null && updatedIds(t1.payload()).equals(List.of("n_title")),
                t1.payload() == null ? "no payload" : "updated=" + updatedIds(t1.payload()));
        check(c1, "noAddedOrRemoved", t1.payload() != null && addedIds(t1.payload()).isEmpty()
                && removedIds(t1.payload()).isEmpty(), t1.payload() == null ? "no payload" : "added="
                + addedIds(t1.payload()) + " removed=" + removedIds(t1.payload()));
        check(c1, "titleTextUpdated", "订单列表".equals(textProp(t1.payload(), "n_title")),
                "text=" + textProp(t1.payload(), "n_title"));
        check(c1, "titleFontSize22", numEquals(styleProp(t1.payload(), "n_title", "fontSize"), 22),
                "fontSize=" + styleProp(t1.payload(), "n_title", "fontSize"));
        check(c1, "titleColor2563eb", "#2563eb".equalsIgnoreCase(String.valueOf(styleProp(t1.payload(), "n_title",
                "color"))), "color=" + styleProp(t1.payload(), "n_title", "color"));
        check(c1, "promptPatchSystem", t1.promptPatchSystem(), "firstSystemPromptHasPatchRules");
        check(c1, "promptPatchMode", t1.promptPatchMode(), "userPromptHasPatchMode");
        check(c1, "promptPageSummary", t1.promptHasPageSummary(), "userPromptHasPageSummary");
        check(c1, "promptNoSensitiveLeak", !t1.promptLeakedSensitive(), "no dataSource/events handler in prompt");
        check(c1, "sessionTurnRecorded", t1.sessionTurnCount() == 1 && t1.historySize() == 1
                && t1.sessionBaseRevision() != null && t1.sessionBaseRevision() == 3
                && Objects.equals(t1.lastDraftId(), t1.result().draftId())
                && t1.lastErrorCode() == null,
                "turnCount=" + t1.sessionTurnCount() + " history=" + t1.historySize()
                        + " baseRevision=" + t1.sessionBaseRevision() + " lastDraftId=" + t1.lastDraftId());
        check(c1, "revisionAdvanced", t1.revisionAfter() == 4, "revisionAfter=" + t1.revisionAfter());
        scenarios.add(scenarioResult("turn-1-edit-title", "无选区整页：style+props 只改 n_title 元素", 3,
                t1, c1));

        // 场景 2：选中 n_title 选区，只允许改 n_title，历史上下文进入提示词
        TurnOutcome t2 = runner.run("turn-2-selection-edit", "把选中的标题文本改成「全部订单」。",
                "{\"nodeIds\":[\"n_title\"]}", null);
        String ctx2 = contextSection(t2.firstUserPrompt());
        List<Map<String, Object>> c2 = new ArrayList<>();
        check(c2, "runSucceeded", t2.result().succeeded(), t2.result().errorCode());
        check(c2, "updatedOnlyTitle", t2.payload() != null && updatedIds(t2.payload()).equals(List.of("n_title")),
                t2.payload() == null ? "no payload" : "updated=" + updatedIds(t2.payload()));
        check(c2, "titleTextUpdated", "全部订单".equals(textProp(t2.payload(), "n_title")),
                "text=" + textProp(t2.payload(), "n_title"));
        check(c2, "selectionScopeRespected", t2.payload() != null && addedIds(t2.payload()).isEmpty()
                && removedIds(t2.payload()).isEmpty(), t2.payload() == null ? "no payload" : "scope ok");
        check(c2, "historyInPrompt", t2.promptHasHistory() && t2.firstUserPrompt() != null
                && t2.firstUserPrompt().contains("- 第1轮："), "historyBlockPresent");
        check(c2, "pageSummaryReflectsTurn1", ctx2.contains("订单列表") && !ctx2.contains("订单管理"),
                "pageSummaryUpdatedBeforeTurn2");
        check(c2, "pageSummaryNodeCount4", ctx2.contains("页面摘要（节点数=4"), "nodeCount=4");
        check(c2, "promptNoSensitiveLeak", !t2.promptLeakedSensitive(), "no dataSource/events handler in prompt");
        check(c2, "sessionTurnRecorded", t2.sessionTurnCount() == 2 && t2.historySize() == 2
                && t2.sessionBaseRevision() != null && t2.sessionBaseRevision() == 4
                && t2.lastErrorCode() == null,
                "turnCount=" + t2.sessionTurnCount() + " history=" + t2.historySize()
                        + " baseRevision=" + t2.sessionBaseRevision());
        check(c2, "revisionAdvanced", t2.revisionAfter() == 5, "revisionAfter=" + t2.revisionAfter());
        scenarios.add(scenarioResult("turn-2-selection-edit", "选区 n_title：历史上下文 + 摘要反映第 1 轮修改", 4,
                t2, c2));

        // 场景 3：选中 n_root（父节点允许操作子孙）同时改 n_desc 与 n_btn 文案
        TurnOutcome t3 = runner.run("turn-3-batch-selection-edit",
                "把id为n_desc的描述节点文本改成「共 128 条订单」，并把id为n_btn的按钮文案改成「导出」。",
                "{\"nodeIds\":[\"n_root\"]}", null);
        List<Map<String, Object>> c3 = new ArrayList<>();
        check(c3, "runSucceeded", t3.result().succeeded(), t3.result().errorCode());
        check(c3, "descTextUpdated", "共 128 条订单".equals(textProp(t3.payload(), "n_desc")),
                "text=" + textProp(t3.payload(), "n_desc"));
        check(c3, "btnTextUpdated", "导出".equals(textProp(t3.payload(), "n_btn")),
                "text=" + textProp(t3.payload(), "n_btn"));
        check(c3, "noAddedOrRemoved", t3.payload() != null && addedIds(t3.payload()).isEmpty()
                && removedIds(t3.payload()).isEmpty(), t3.payload() == null ? "no payload"
                : "added=" + addedIds(t3.payload()) + " removed=" + removedIds(t3.payload()));
        check(c3, "updatedOnlyDescAndBtn", t3.payload() != null
                && new java.util.HashSet<>(updatedIds(t3.payload())).equals(java.util.Set.of("n_desc", "n_btn")),
                t3.payload() == null ? "no payload" : "updated=" + updatedIds(t3.payload()));
        check(c3, "historyInPrompt", t3.promptHasHistory() && t3.firstUserPrompt() != null
                && t3.firstUserPrompt().contains("- 第2轮："), "historyBlockPresent");
        check(c3, "promptNoSensitiveLeak", !t3.promptLeakedSensitive(), "no dataSource/events handler in prompt");
        check(c3, "sessionTurnRecorded", t3.sessionTurnCount() == 3 && t3.historySize() == 3
                && t3.sessionBaseRevision() != null && t3.sessionBaseRevision() == 5
                && t3.lastErrorCode() == null,
                "turnCount=" + t3.sessionTurnCount() + " history=" + t3.historySize());
        check(c3, "revisionAdvanced", t3.revisionAfter() == 6, "revisionAfter=" + t3.revisionAfter());
        scenarios.add(scenarioResult("turn-3-batch-selection-edit", "选区 n_root：子孙节点 n_desc/n_btn 批量 props 修改",
                5, t3, c3));

        // 场景 4：删除 n_desc（按 id remove，nodeCount 4 -> 3）
        TurnOutcome t4 = runner.run("turn-4-remove", "删除id为n_desc的描述节点。", "{}", null);
        List<Map<String, Object>> c4 = new ArrayList<>();
        check(c4, "runSucceeded", t4.result().succeeded(), t4.result().errorCode());
        check(c4, "descRemoved", t4.payload() != null && removedIds(t4.payload()).contains("n_desc")
                && t4.payload().deletes().contains("n_desc"),
                t4.payload() == null ? "no payload" : "removed=" + removedIds(t4.payload())
                        + " deletes=" + t4.payload().deletes());
        check(c4, "nodeCountReducedToOne", t4.payload() != null && t4.payload().nodeCount() == 3,
                t4.payload() == null ? "no payload" : "nodeCount=" + t4.payload().nodeCount());
        check(c4, "noAddedOrUpdatedOtherNodes", t4.payload() != null && addedIds(t4.payload()).isEmpty()
                && updatedIds(t4.payload()).isEmpty(), t4.payload() == null ? "no payload"
                : "added=" + addedIds(t4.payload()) + " updated=" + updatedIds(t4.payload()));
        check(c4, "historyInPrompt", t4.promptHasHistory() && t4.firstUserPrompt() != null
                && t4.firstUserPrompt().contains("- 第3轮："), "historyBlockPresent");
        check(c4, "promptNoSensitiveLeak", !t4.promptLeakedSensitive(), "no dataSource/events handler in prompt");
        check(c4, "sessionTurnRecorded", t4.sessionTurnCount() == 4 && t4.historySize() == 4
                && t4.sessionBaseRevision() != null && t4.sessionBaseRevision() == 6
                && t4.lastErrorCode() == null,
                "turnCount=" + t4.sessionTurnCount() + " history=" + t4.historySize());
        check(c4, "revisionAdvanced", t4.revisionAfter() == 7, "revisionAfter=" + t4.revisionAfter());
        scenarios.add(scenarioResult("turn-4-remove", "按元素 id 删除 n_desc，nodeCount 4→3", 6, t4, c4));

        // 场景 5：过期 baseRevision=3 冲突，必须在调用模型前安全拒绝并保留会话上下文与草稿引用
        int modelCallsBeforeConflict = modelPort.requests.size();
        TurnOutcome t5 = runner.run("turn-5-stale-revision-conflict", "把标题改成「旧版本修改」。", "{}", 3);
        List<Map<String, Object>> c5 = new ArrayList<>();
        check(c5, "runFailed", t5.result().status() == GenerationStatus.FAILED, "status=" + t5.result().status());
        check(c5, "errorCodeRevisionConflict", "REVISION_CONFLICT".equals(t5.result().errorCode()),
                "errorCode=" + t5.result().errorCode());
        check(c5, "noDraftCreated", t5.result().draftId() == null && t5.payload() == null,
                "draftId=" + t5.result().draftId());
        check(c5, "modelNotCalled", modelPort.requests.size() == modelCallsBeforeConflict
                        && t5.modelCalls() == 0,
                "modelCalls=" + t5.modelCalls());
        check(c5, "revisionUnchanged", t5.revisionAfter() == t5.revisionBefore()
                && t5.revisionAfter() == 7, "revision=" + t5.revisionAfter());
        check(c5, "sessionErrorRecordedWithoutLosingContext",
                "REVISION_CONFLICT".equals(t5.lastErrorCode()) && t5.sessionTurnCount() == 4
                        && t5.historySize() == 4
                        && Objects.equals(t5.lastDraftId(), t4.result().draftId()),
                "lastErrorCode=" + t5.lastErrorCode() + " turnCount=" + t5.sessionTurnCount()
                        + " history=" + t5.historySize() + " lastDraftId=" + t5.lastDraftId());
        check(c5, "resultSummaryCarriesRevisions", t5.result().run().getResultSummaryJson() != null
                        && t5.result().run().getResultSummaryJson().contains("\"baseRevision\":3")
                        && t5.result().run().getResultSummaryJson().contains("\"latestRevision\":7"),
                "resultSummary has baseRevision/latestRevision");
        scenarios.add(scenarioResult("turn-5-stale-revision-conflict", "过期 baseRevision=3 冲突安全拒绝（不调模型/不落草稿/保留会话）",
                3, t5, c5));

        // 场景 6：刷新后使用最新 revision=7 继续编辑，提示词应含完整历史且页面摘要反映删除后的 3 节点
        TurnOutcome t6 = runner.run("turn-6-refresh-and-continue", "把标题节点的文本改成「订单中心」。", "{}", null);
        String ctx6 = contextSection(t6.firstUserPrompt());
        List<Map<String, Object>> c6 = new ArrayList<>();
        check(c6, "runSucceeded", t6.result().succeeded(), t6.result().errorCode());
        check(c6, "titleTextUpdated", "订单中心".equals(textProp(t6.payload(), "n_title")),
                "text=" + textProp(t6.payload(), "n_title"));
        check(c6, "updatedOnlyTitle", t6.payload() != null && updatedIds(t6.payload()).equals(List.of("n_title")),
                t6.payload() == null ? "no payload" : "updated=" + updatedIds(t6.payload()));
        check(c6, "historyIncludesFourTurns", t6.promptHasHistory() && t6.firstUserPrompt() != null
                        && t6.firstUserPrompt().contains("- 第1轮：") && t6.firstUserPrompt().contains("- 第4轮：")
                        && t6.firstUserPrompt().contains("删除"),
                "historyTurns1to4Present");
        check(c6, "pageSummaryReflectsAppliedState", ctx6.contains("页面摘要（节点数=3")
                        && ctx6.contains("全部订单") && ctx6.contains("导出") && !ctx6.contains("[n_desc]"),
                "nodeCount3/title=全部订单/btn=导出/no n_desc");
        check(c6, "promptNoSensitiveLeak", !t6.promptLeakedSensitive(), "no dataSource/events handler in prompt");
        check(c6, "sessionErrorCleared", t6.lastErrorCode() == null && t6.sessionTurnCount() == 5
                        && t6.historySize() == 5 && t6.sessionBaseRevision() != null
                        && t6.sessionBaseRevision() == 7,
                "turnCount=" + t6.sessionTurnCount() + " lastErrorCode=" + t6.lastErrorCode()
                        + " baseRevision=" + t6.sessionBaseRevision());
        check(c6, "revisionAdvanced", t6.revisionAfter() == 8, "revisionAfter=" + t6.revisionAfter());
        scenarios.add(scenarioResult("turn-6-refresh-and-continue",
                "刷新到 revision=7 后继续编辑：完整历史 + 摘要反映 3 节点", 7, t6, c6));

        // ---------------- 聚合与输出 ----------------
        List<TurnOutcome> allTurns = List.of(t1, t2, t3, t4, t5, t6);
        int passedScenarios = 0;
        int totalChecks = 0;
        int passedChecks = 0;
        for (Map<String, Object> s : scenarios) {
            if (Boolean.TRUE.equals(s.get("passed"))) {
                passedScenarios++;
            }
            for (Object c : (List<?>) s.get("checks")) {
                Map<?, ?> check = (Map<?, ?>) c;
                totalChecks++;
                if (Boolean.TRUE.equals(check.get("pass"))) {
                    passedChecks++;
                }
            }
        }
        int totalModelCalls = modelPort.requests.size();
        int totalPromptTokens = 0;
        int totalCompletionTokens = 0;
        int totalRepairs = 0;
        int errorEvents = 0;
        for (TurnOutcome t : allTurns) {
            StudioAiGeneration run = t.result().run();
            totalPromptTokens += run.getPromptTokens() == null ? 0 : run.getPromptTokens();
            totalCompletionTokens += run.getCompletionTokens() == null ? 0 : run.getCompletionTokens();
            totalRepairs += run.getRepairCount() == null ? 0 : run.getRepairCount();
        }
        boolean sensitiveLeakFree = allTurns.stream().noneMatch(TurnOutcome::promptLeakedSensitive);
        boolean conflictRejected = "REVISION_CONFLICT".equals(t5.result().errorCode())
                && "REVISION_CONFLICT".equals(t5.lastErrorCode())
                && t5.modelCalls() == 0 && t5.historySize() == 4
                && Objects.equals(t5.lastDraftId(), t4.result().draftId());
        boolean historyContinuous = t2.promptHasHistory() && t3.promptHasHistory()
                && t4.promptHasHistory() && t6.promptHasHistory();
        boolean elementIdOnly = t1.payload() != null && updatedIds(t1.payload()).equals(List.of("n_title"))
                && t2.payload() != null && updatedIds(t2.payload()).equals(List.of("n_title"))
                && t3.payload() != null && updatedIds(t3.payload()).stream()
                .allMatch(id -> id.equals("n_desc") || id.equals("n_btn"))
                && t4.payload() != null && removedIds(t4.payload()).contains("n_desc")
                && t6.payload() != null && updatedIds(t6.payload()).equals(List.of("n_title"));
        boolean revisionsMonotonic = t1.revisionAfter() == 4 && t2.revisionAfter() == 5
                && t3.revisionAfter() == 6 && t4.revisionAfter() == 7 && t5.revisionAfter() == 7
                && t6.revisionAfter() == 8;

        Map<String, Object> aggregate = new LinkedHashMap<>();
        aggregate.put("totalScenarios", scenarios.size());
        aggregate.put("passedScenarios", passedScenarios);
        aggregate.put("failedScenarios", scenarios.size() - passedScenarios);
        aggregate.put("totalChecks", totalChecks);
        aggregate.put("passedChecks", passedChecks);
        aggregate.put("allChecksPassed", passedChecks == totalChecks);
        aggregate.put("modelCalls", totalModelCalls);
        aggregate.put("promptTokens", totalPromptTokens);
        aggregate.put("completionTokens", totalCompletionTokens);
        aggregate.put("totalRepairRounds", totalRepairs);
        aggregate.put("multiTurnContinuity", historyContinuous);
        aggregate.put("elementIdPatchOnly", elementIdOnly);
        aggregate.put("conflictSafelyRejected", conflictRejected);
        aggregate.put("sensitiveFieldLeakFree", sensitiveLeakFree);
        aggregate.put("revisionProgressionMonotonic", revisionsMonotonic);
        aggregate.put("finalRevision", revision[0]);
        aggregate.put("finalNodeCount", countNodes(content[0]));

        Map<String, Object> gatewayInfo = new LinkedHashMap<>();
        gatewayInfo.put("capability", "chat");
        gatewayInfo.put("endpointCode", endpointCode);
        gatewayInfo.put("model", model);
        gatewayInfo.put("baseUrl", baseUrl);
        gatewayInfo.put("apiKeyRef", "env://WORKAI_AI_API_KEY");
        gatewayInfo.put("endpointStatus", "ACTIVE");
        gatewayInfo.put("note", "单个 ACTIVE chat 端点，经真实 ModelGatewayStudioGenerationModelAdapter/WorkAiModelGatewayAdapter/OpenAiCompatibleLlmGateway；密钥不打印不落盘");

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("schemaVersion", "studio.ai.multi-turn.eval/v1");
        output.put("taskId", "STUDIO-AI-10");
        output.put("status", "COMPLETED");
        output.put("generatedAt", OffsetDateTime.now().toString());
        output.put("generator", "evidence/STUDIO-AI-10/eval/MultiTurnEvalRunner.java");
        output.put("gateway", gatewayInfo);
        Map<String, Object> scenarioSet = new LinkedHashMap<>();
        scenarioSet.put("pageId", PAGE_ID);
        scenarioSet.put("sessionId", SESSION_ID);
        scenarioSet.put("initialRevision", INITIAL_REVISION);
        scenarioSet.put("initialNodeIds", List.of("n_root", "n_title", "n_desc", "n_btn"));
        scenarioSet.put("draftServiceMode", "local-stub-matching-createPatchDraft-conflict-semantics（不写 DB/Action Gateway）");
        scenarioSet.put("revisionProgression", "每轮成功后 runner 将补丁 upserts/deletes 应用到本地页面并 revision+1，模拟用户应用草稿");
        output.put("scenarioSet", scenarioSet);
        output.put("scenarios", scenarios);
        output.put("aggregate", aggregate);
        List<String> limitations = new ArrayList<>();
        limitations.add("草稿服务为本地替身（按真实 createPatchDraft 的 expectedBaseRevision 冲突语义校验，返回 DRAFT 草稿；未写 studio_ai_draft 表、未走 Action Gateway apply）");
        limitations.add("多轮页面演化由 runner 在成功后把 upserts/deletes 应用到本地页面并 revision+1 模拟；未对运行中的 Spring 服务做真实 HTTP+PostgreSQL 端到端集成");
        limitations.add("评测样本为 6 场景（含 1 个冲突场景，共 5 次成功编辑），非大规模统计样本；真实模型输出确定性受温度 0.2 与上游影响");
        limitations.add("仓库测试集禁止真实 LLM 调用，本 runner 仅作为 evidence 目录下的离线评测入口，不进入 maven 测试");
        output.put("limitations", limitations);
        output.put("notCompleted", List.of(
                "未执行真实 PostgreSQL 上的 studio_ai_session 读写端到端（表结构/约束/回滚已由 evidence/STUDIO-AI-10/ddl-verify.py 验证）",
                "未对浏览器前端多轮交互做 E2E（本任务为后端交付）"));

        Files.writeString(resultFile, PRETTY.writeValueAsString(output), StandardCharsets.UTF_8);
        log("scenarios=" + scenarios.size() + " passed=" + passedScenarios + " checks=" + passedChecks + "/" + totalChecks
                + " modelCalls=" + totalModelCalls + " promptTokens=" + totalPromptTokens
                + " completionTokens=" + totalCompletionTokens + " repairs=" + totalRepairs
                + " resultFile=" + resultFile);
        for (Map<String, Object> s : scenarios) {
            log("scenario=" + s.get("name") + " passed=" + s.get("passed") + " status=" + s.get("status")
                    + " errorCode=" + s.get("errorCode") + " repairCount=" + s.get("repairCount")
                    + " modelCalls=" + s.get("modelCalls") + " added=" + s.get("added")
                    + " updated=" + s.get("updated") + " removed=" + s.get("removed")
                    + " checks=" + s.get("passedChecks") + "/" + s.get("totalChecks"));
        }
        System.exit(passedScenarios == scenarios.size() ? 0 : 1);
    }

    // ---------------- 执行与结果封装 ----------------

    private static final class Runner {
        private final StudioAiGenerationApplicationService service;
        private final RecordingModelPort modelPort;
        private final List<PatchDraftPayload> payloadLog;
        private final InMemorySessionRepository sessionRepository;
        private final int[] revision;
        private final String[] content;

        private Runner(StudioAiGenerationApplicationService service, RecordingModelPort modelPort,
                       List<PatchDraftPayload> payloadLog, InMemorySessionRepository sessionRepository,
                       int[] revision, String[] content) {
            this.service = service;
            this.modelPort = modelPort;
            this.payloadLog = payloadLog;
            this.sessionRepository = sessionRepository;
            this.revision = revision;
            this.content = content;
        }

        private TurnOutcome run(String name, String instruction, String selectionJson, Integer baseRevisionOverride)
                throws Exception {
            int baseRevision = baseRevisionOverride != null ? baseRevisionOverride : revision[0];
            int revisionBefore = revision[0];
            int payloadBefore = payloadLog.size();
            int modelBefore = modelPort.requests.size();
            List<String> events = new ArrayList<>();
            GenerationRunCommand command = new GenerationRunCommand(
                    TENANT, USER_ID, false, GenerationIntent.EDIT_PAGE, PROJECT_ID, PAGE_ID, SESSION_ID,
                    null, null, instruction, "{}", selectionJson, 2048, null, null, 120_000L,
                    null, null, null, null, null, baseRevision);
            long start = System.nanoTime();
            GenerationRunResult result = service.run(command, new GenerationCancelToken(), e -> events.add(e.name()));
            long durationMs = (System.nanoTime() - start) / 1_000_000L;

            List<StudioGenerationModelPort.GenerateRequest> delta =
                    new ArrayList<>(modelPort.requests.subList(modelBefore, modelPort.requests.size()));
            PatchDraftPayload payload = payloadLog.size() > payloadBefore
                    ? payloadLog.get(payloadLog.size() - 1) : null;

            StudioAiSession session = sessionRepository.selectBySessionId(SESSION_ID);
            int sessionTurnCount = session == null || session.getTurnCount() == null ? 0 : session.getTurnCount();
            String historyJson = session == null ? "[]" : session.getHistoryJson();
            int historySize = SessionContextAssembler.historyEntries(historyJson).size();
            String lastErrorCode = session == null ? null : session.getLastErrorCode();
            Long lastDraftId = session == null ? null : session.getLastDraftId();
            Integer sessionBaseRevision = session == null ? null : session.getBaseRevision();

            String allPrompts = delta.stream()
                    .map(r -> (r.systemPrompt() == null ? "" : r.systemPrompt()) + "\n"
                            + (r.userPrompt() == null ? "" : r.userPrompt()))
                    .collect(Collectors.joining("\n"));
            boolean promptPatchSystem = !delta.isEmpty() && delta.get(0).systemPrompt() != null
                    && delta.get(0).systemPrompt().contains("元素级补丁生成器");
            boolean promptPatchMode = !delta.isEmpty() && delta.get(0).userPrompt() != null
                    && delta.get(0).userPrompt().contains("模式：多轮元素级编辑");
            boolean promptHasPageSummary = allPrompts.contains("页面摘要（节点数=");
            boolean promptHasHistory = allPrompts.contains("历史轮次（最近成功编辑）");
            boolean promptLeakedSensitive = allPrompts.contains("ds_orders_secret")
                    || allPrompts.contains("openSecretPanel");
            String firstUserPrompt = delta.isEmpty() ? null : delta.get(0).userPrompt();
            String lastUserPrompt = delta.isEmpty() ? null : delta.get(delta.size() - 1).userPrompt();

            int revisionAfter = revisionBefore;
            if (result.succeeded() && payload != null) {
                content[0] = applyPayload(content[0], payload);
                revision[0] = revision[0] + 1;
                revisionAfter = revision[0];
            }
            TurnOutcome out = new TurnOutcome(result, durationMs, delta.size(), payload, sessionTurnCount,
                    historySize, lastErrorCode, lastDraftId, sessionBaseRevision, events, promptPatchSystem,
                    promptPatchMode, promptHasPageSummary, promptHasHistory, promptLeakedSensitive,
                    firstUserPrompt, lastUserPrompt, revisionBefore, revisionAfter);
            log("turn=" + name + " status=" + result.status() + " errorCode=" + result.errorCode()
                    + " draftId=" + result.draftId() + " repairCount=" + result.run().getRepairCount()
                    + " modelCalls=" + delta.size() + " durationMs=" + durationMs
                    + " revision=" + revisionBefore + "->" + revisionAfter
                    + (payload == null ? "" : " added=" + payload.added() + " updated=" + payload.updated()
                    + " removed=" + payload.removed() + " appliedOps=" + payload.appliedOps()));
            return out;
        }
    }

    private static final class TurnOutcome {
        private final GenerationRunResult result;
        private final long durationMs;
        private final int modelCalls;
        private final PatchDraftPayload payload;
        private final int sessionTurnCount;
        private final int historySize;
        private final String lastErrorCode;
        private final Long lastDraftId;
        private final Integer sessionBaseRevision;
        private final List<String> eventNames;
        private final boolean promptPatchSystem;
        private final boolean promptPatchMode;
        private final boolean promptHasPageSummary;
        private final boolean promptHasHistory;
        private final boolean promptLeakedSensitive;
        private final String firstUserPrompt;
        private final String lastUserPrompt;
        private final int revisionBefore;
        private final int revisionAfter;

        private TurnOutcome(GenerationRunResult result, long durationMs, int modelCalls, PatchDraftPayload payload,
                            int sessionTurnCount, int historySize, String lastErrorCode, Long lastDraftId,
                            Integer sessionBaseRevision, List<String> eventNames, boolean promptPatchSystem,
                            boolean promptPatchMode, boolean promptHasPageSummary, boolean promptHasHistory,
                            boolean promptLeakedSensitive, String firstUserPrompt, String lastUserPrompt,
                            int revisionBefore, int revisionAfter) {
            this.result = result;
            this.durationMs = durationMs;
            this.modelCalls = modelCalls;
            this.payload = payload;
            this.sessionTurnCount = sessionTurnCount;
            this.historySize = historySize;
            this.lastErrorCode = lastErrorCode;
            this.lastDraftId = lastDraftId;
            this.sessionBaseRevision = sessionBaseRevision;
            this.eventNames = eventNames;
            this.promptPatchSystem = promptPatchSystem;
            this.promptPatchMode = promptPatchMode;
            this.promptHasPageSummary = promptHasPageSummary;
            this.promptHasHistory = promptHasHistory;
            this.promptLeakedSensitive = promptLeakedSensitive;
            this.firstUserPrompt = firstUserPrompt;
            this.lastUserPrompt = lastUserPrompt;
            this.revisionBefore = revisionBefore;
            this.revisionAfter = revisionAfter;
        }

        GenerationRunResult result() { return result; }
        int modelCalls() { return modelCalls; }
        PatchDraftPayload payload() { return payload; }
        int sessionTurnCount() { return sessionTurnCount; }
        int historySize() { return historySize; }
        String lastErrorCode() { return lastErrorCode; }
        Long lastDraftId() { return lastDraftId; }
        Integer sessionBaseRevision() { return sessionBaseRevision; }
        boolean promptPatchSystem() { return promptPatchSystem; }
        boolean promptPatchMode() { return promptPatchMode; }
        boolean promptHasPageSummary() { return promptHasPageSummary; }
        boolean promptHasHistory() { return promptHasHistory; }
        boolean promptLeakedSensitive() { return promptLeakedSensitive; }
        String firstUserPrompt() { return firstUserPrompt; }
        String lastUserPrompt() { return lastUserPrompt; }
        int revisionBefore() { return revisionBefore; }
        int revisionAfter() { return revisionAfter; }
    }

    private static Map<String, Object> scenarioResult(String name, String description, int baseRevision,
                                                      TurnOutcome t, List<Map<String, Object>> checks) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("name", name);
        s.put("description", description);
        s.put("baseRevisionRequested", baseRevision);
        s.put("runId", t.result().runId());
        s.put("status", t.result().status().name());
        s.put("errorCode", t.result().errorCode());
        s.put("draftId", t.result().draftId());
        s.put("repairCount", t.result().run().getRepairCount());
        s.put("modelCalls", t.modelCalls());
        s.put("durationMs", t.durationMs);
        s.put("promptTokens", t.result().run().getPromptTokens());
        s.put("completionTokens", t.result().run().getCompletionTokens());
        s.put("added", addedIds(t.payload()));
        s.put("updated", updatedIds(t.payload()));
        s.put("removed", removedIds(t.payload()));
        s.put("deletes", t.payload() == null ? List.of() : t.payload().deletes());
        s.put("appliedOps", t.payload() == null ? List.of() : t.payload().appliedOps());
        s.put("nodeCountAfterPatch", t.payload() == null ? null : t.payload().nodeCount());
        s.put("revisionBefore", t.revisionBefore());
        s.put("revisionAfter", t.revisionAfter());
        s.put("sessionTurnCount", t.sessionTurnCount());
        s.put("sessionHistorySize", t.historySize());
        s.put("sessionLastDraftId", t.lastDraftId());
        s.put("sessionBaseRevision", t.sessionBaseRevision());
        s.put("sessionLastErrorCode", t.lastErrorCode());
        s.put("promptChecks", Map.of(
                "patchSystemPrompt", t.promptPatchSystem(),
                "patchUserMode", t.promptPatchMode(),
                "pageSummaryPresent", t.promptHasPageSummary(),
                "historyPresent", t.promptHasHistory(),
                "sensitiveLeakFree", !t.promptLeakedSensitive()));
        s.put("events", t.eventNames);
        int passed = 0;
        for (Map<String, Object> check : checks) {
            if (Boolean.TRUE.equals(check.get("pass"))) {
                passed++;
            }
        }
        s.put("totalChecks", checks.size());
        s.put("passedChecks", passed);
        s.put("passed", passed == checks.size());
        s.put("checks", checks);
        return s;
    }

    private static void check(List<Map<String, Object>> checks, String name, boolean pass, String detail) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("name", name);
        c.put("pass", pass);
        c.put("detail", detail == null ? "" : detail);
        checks.add(c);
    }

    // ---------------- 页面/补丁辅助 ----------------

    private static String applyPayload(String contentJson, PatchDraftPayload payload) throws Exception {
        ObjectNode root = (ObjectNode) M.readTree(contentJson);
        ArrayNode nodes = root.has("nodes") && root.get("nodes").isArray()
                ? (ArrayNode) root.get("nodes") : M.createArrayNode();
        Map<String, ObjectNode> byId = new LinkedHashMap<>();
        for (JsonNode node : nodes) {
            if (node.isObject()) {
                byId.put(node.path("id").asText(), (ObjectNode) node);
            }
        }
        for (Map<String, Object> upsert : payload.upserts()) {
            ObjectNode node = (ObjectNode) M.valueToTree(upsert);
            byId.put(String.valueOf(upsert.get("id")), node);
        }
        for (String delete : payload.deletes()) {
            byId.remove(delete);
        }
        ArrayNode rebuilt = M.createArrayNode();
        byId.values().forEach(rebuilt::add);
        root.set("nodes", rebuilt);
        return M.writeValueAsString(root);
    }

    private static List<String> addedIds(PatchDraftPayload payload) {
        return changeIds(payload, "added");
    }

    private static List<String> updatedIds(PatchDraftPayload payload) {
        return changeIds(payload, "updated");
    }

    private static List<String> removedIds(PatchDraftPayload payload) {
        return changeIds(payload, "removed");
    }

    /** 从补丁载荷 changes（[{nodeId, kind, fields}]）提取指定 kind 的节点 id 列表。 */
    private static List<String> changeIds(PatchDraftPayload payload, String kind) {
        List<String> ids = new ArrayList<>();
        if (payload == null || payload.changes() == null) {
            return ids;
        }
        for (Map<String, Object> change : payload.changes()) {
            if (kind.equals(String.valueOf(change.get("kind")))) {
                ids.add(String.valueOf(change.get("nodeId")));
            }
        }
        return ids;
    }

    private static Map<String, Object> upsert(PatchDraftPayload payload, String id) {
        if (payload == null) {
            return null;
        }
        for (Map<String, Object> node : payload.upserts()) {
            if (id.equals(String.valueOf(node.get("id")))) {
                return node;
            }
        }
        return null;
    }

    private static String textProp(PatchDraftPayload payload, String id) {
        Map<String, Object> node = upsert(payload, id);
        if (node == null || !(node.get("props") instanceof Map<?, ?> props)) {
            return null;
        }
        Object text = props.get("text");
        return text == null ? null : String.valueOf(text);
    }

    private static Object styleProp(PatchDraftPayload payload, String id, String key) {
        Map<String, Object> node = upsert(payload, id);
        if (node == null || !(node.get("style") instanceof Map<?, ?> style)) {
            return null;
        }
        return style.get(key);
    }

    private static boolean numEquals(Object value, double expected) {
        return value instanceof Number number && Double.compare(number.doubleValue(), expected) == 0;
    }

    private static String contextSection(String userPrompt) {
        if (userPrompt == null) {
            return "";
        }
        int start = userPrompt.indexOf("会话上下文（页面摘要与历史轮次，已按预算裁剪）：");
        if (start < 0) {
            return "";
        }
        int end = userPrompt.indexOf("选区摘要：", start);
        return end > start ? userPrompt.substring(start, end) : userPrompt.substring(start);
    }

    private static int countNodes(String contentJson) {
        try {
            JsonNode nodes = M.readTree(contentJson).get("nodes");
            return nodes == null || !nodes.isArray() ? 0 : nodes.size();
        } catch (Exception e) {
            return -1;
        }
    }

    private static SysModelEndpoint endpoint(long id, String code, String model, String capabilities,
                                             int priority, String baseUrl) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id);
        e.setTenantId(TENANT);
        e.setCode(code);
        e.setProvider("aliyun-dashscope");
        e.setModel(model);
        e.setCapabilities(capabilities);
        e.setPriority(priority);
        e.setWeight(100);
        e.setStatus("ACTIVE");
        e.setApiKeyRef("env://WORKAI_AI_API_KEY");
        e.setBaseUrl(baseUrl);
        e.setQuotaTokens(200000);
        e.setCostPer1k(new BigDecimal("0.01"));
        e.setDataRegion("CN");
        return e;
    }

    @SuppressWarnings("unchecked")
    private static <T> T mapperProxy(Class<T> type, AtomicReference<List<SysModelEndpoint>> endpointRef) {
        InvocationHandler handler = (proxy, method, args) -> {
            String n = method.getName();
            if ("selectList".equals(n)) {
                return new ArrayList<>(endpointRef.get());
            }
            if ("insert".equals(n) || "updateById".equals(n)) {
                return 1;
            }
            if ("selectCount".equals(n)) {
                return 0L;
            }
            if ("toString".equals(n)) {
                return "endpointMapperProxy";
            }
            if ("hashCode".equals(n)) {
                return System.identityHashCode(proxy);
            }
            if ("equals".equals(n)) {
                return proxy == args[0];
            }
            Class<?> rt = method.getReturnType();
            if (rt == boolean.class) return false;
            if (rt == int.class) return 0;
            if (rt == long.class) return 0L;
            if (rt == double.class) return 0d;
            if (rt.isPrimitive()) return 0;
            return null;
        };
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private static void log(String message) {
        System.out.println("[STUDIO-AI-10 EVAL] " + message);
    }

    // ---------------- 记录型模型端口（只记录请求，不打印与落盘 prompt 原文） ----------------

    private static final class RecordingModelPort implements StudioGenerationModelPort {
        private final StudioGenerationModelPort delegate;
        private final List<GenerateRequest> requests = new ArrayList<>();

        private RecordingModelPort(StudioGenerationModelPort delegate) {
            this.delegate = delegate;
        }

        @Override
        public GenerateResult generate(GenerateRequest request) {
            requests.add(request);
            return delegate.generate(request);
        }
    }

    // ---------------- 内存仓储（不写 DB；与单测夹具同口径） ----------------

    private static final class InMemoryGenerationRepository implements StudioAiGenerationRepository {
        private final List<StudioAiGeneration> rows = new ArrayList<>();
        private long sequence = 1L;

        @Override
        public int insert(StudioAiGeneration generation) {
            generation.setId(sequence++);
            rows.add(generation);
            return 1;
        }

        @Override
        public int updateRun(StudioAiGeneration generation) {
            for (int i = 0; i < rows.size(); i++) {
                if (Objects.equals(rows.get(i).getId(), generation.getId())) {
                    rows.set(i, generation);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public StudioAiGeneration selectById(Long id) {
            return rows.stream().filter(r -> Objects.equals(r.getId(), id)).findFirst().orElse(null);
        }

        @Override
        public StudioAiGeneration selectByRunId(String runId) {
            return rows.stream().filter(r -> Objects.equals(r.getRunId(), runId)).findFirst().orElse(null);
        }

        @Override
        public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
            return rows.stream()
                    .filter(r -> projectId == null || Objects.equals(projectId, r.getProjectId()))
                    .filter(r -> pageId == null || Objects.equals(pageId, r.getPageId()))
                    .filter(r -> status == null || Objects.equals(status, r.getStatus()))
                    .sorted(Comparator.comparing(StudioAiGeneration::getId).reversed())
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        }
    }

    private static final class InMemorySessionRepository implements StudioAiSessionRepository {
        private final List<StudioAiSession> rows = new ArrayList<>();
        private long sequence = 1L;

        @Override
        public int insert(StudioAiSession session) {
            boolean duplicate = rows.stream().anyMatch(r -> Objects.equals(r.getSessionId(), session.getSessionId()));
            if (duplicate) {
                throw new IllegalStateException("duplicate session_id: " + session.getSessionId());
            }
            session.setId(sequence++);
            rows.add(session);
            return 1;
        }

        @Override
        public int updateContext(StudioAiSession session) {
            for (int i = 0; i < rows.size(); i++) {
                if (Objects.equals(rows.get(i).getId(), session.getId())) {
                    rows.set(i, session);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public StudioAiSession selectById(Long id) {
            return rows.stream().filter(r -> Objects.equals(r.getId(), id)).findFirst().orElse(null);
        }

        @Override
        public StudioAiSession selectBySessionId(String sessionId) {
            return rows.stream().filter(r -> Objects.equals(r.getSessionId(), sessionId)).findFirst().orElse(null);
        }

        @Override
        public List<StudioAiSession> selectListByCondition(Long projectId, Long pageId, String userId,
                                                          String status, int limit) {
            return rows.stream()
                    .filter(r -> projectId == null || Objects.equals(projectId, r.getProjectId()))
                    .filter(r -> pageId == null || Objects.equals(pageId, r.getPageId()))
                    .filter(r -> userId == null || Objects.equals(userId, r.getUserId()))
                    .filter(r -> status == null || Objects.equals(status, r.getStatus()))
                    .sorted(Comparator.comparing(StudioAiSession::getId).reversed())
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        }
    }
}
