package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.context.ContextProperties;
import org.flowengine.studio.application.ai.context.CostBudgetGuard;
import org.flowengine.studio.application.ai.context.GenerationCostTracker;
import org.flowengine.studio.application.ai.context.JsonOutputConstraintAssembler;
import org.flowengine.studio.application.ai.context.PromptVersionRegistry;
import org.flowengine.studio.application.ai.context.StudioContextAssembler;
import org.flowengine.studio.domain.ai.generation.DraftNavigationEvent;
import org.flowengine.studio.domain.ai.generation.DraftPagePlan;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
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
 * 20261227-chenweihua（P2 出口门禁）12 类页面原型真实模型整页生成评测 runner。
 *
 * <p>放在 evidence 目录，不进入仓库测试集；形态对齐 STUDIO-AI-07/10/21/22 的评测 runner：
 * <ul>
 *   <li>真实 {@link ModelGatewayStudioGenerationModelAdapter} + 真实 OpenAiCompatibleLlmGateway +
 *       WorkAiModelGatewayAdapter（ModelGateway chat 能力位），单 ACTIVE 端点由环境变量
 *       WORKAI_AI_MODEL / WORKAI_AI_BASE_URL 构造；密钥只经 env://WORKAI_AI_API_KEY 解析，绝不打印/落盘；</li>
 *   <li>调用真实 {@link StudioAiGenerationApplicationService} 整页流水线，并绑定 STUDIO-AI-13 接线的
 *       上下文装配（StudioContextAssembler）/ 提示词版本（PromptVersionRegistry）/ JSON 输出约束 /
 *       成本统计与预算守卫（GenerationCostTracker + CostBudgetGuard）；</li>
 *   <li>校验器为真实 {@link StrictGenerationValidatorAdapter}（Catalog + ui-document-v2 Schema 严格校验）；</li>
 *   <li>草稿服务用本地替身：只返回 DRAFT 草稿与 previewJson（不写 DB、不走 Action Gateway）；
 *       仓库/落盘用内存替身，因此不会污染现有 39 项目 / 246 页；</li>
 *   <li>12 类页面原型指令取自规划文档 §3.1 表格；逐原型记录检查项、真实 token、修复轮、
 *       模型调用次数、事件序列与结果状态；不修改任何阈值、不伪造数据。</li>
 * </ul>
 */
public class GenerationPrototypeEvalRunner {

    private static final ObjectMapper M = new ObjectMapper();
    private static final ObjectMapper PRETTY = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private static final String TENANT = "000000";
    private static final Long USER_ID = 900001L;
    private static final Long TEST_PROJECT_ID = 990001L;
    private static final String DEFAULT_BASE_URL = "https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1";
    private static final String TASK_ID = "P2-ACCEPTANCE";

    /** 12 类页面原型：id / 名称 / 指令（指令取自规划文档 §3.1 示例指令列）。 */
    private static final List<Prototype> PROTOTYPES = List.of(
            new Prototype("p01-login", "登录/注册页",
                    "生成一个企业 OA 登录页，左侧品牌插画，右侧账号密码+验证码，记住密码"),
            new Prototype("p02-workbench", "门户首页/工作台",
                    "生成一个员工工作台，顶部问候语+4 张统计卡+待办列表+快捷入口+通知公告"),
            new Prototype("p03-dashboard", "数据仪表盘",
                    "生成销售仪表盘：4 个 KPI、折线趋势图、饼图占比、Top10 表格、筛选条件"),
            new Prototype("p04-crud-list", "列表管理页（CRUD）",
                    "生成订单管理列表页：查询区+表格（含状态标签、操作列）+分页+批量操作"),
            new Prototype("p05-tree-table", "树表/层级管理",
                    "生成部门管理：左侧部门树，右侧表格，支持搜索过滤"),
            new Prototype("p06-detail", "详情页",
                    "生成客户详情页：基本信息描述+联系人表格+跟进记录时间线+操作按钮"),
            new Prototype("p07-form", "新建/编辑表单",
                    "生成员工入职登记表单：3 分组，必填校验，选择‘是否有试用期’后显示试用期字段"),
            new Prototype("p08-approval", "审批/流程页",
                    "生成请假审批页：流程进度、表单只读、同意/驳回弹窗"),
            new Prototype("p09-calendar", "日历/排班/会议",
                    "生成会议室预约页：月历视图 + 今日预约列表 + 预约表单"),
            new Prototype("p10-kanban", "看板/任务板",
                    "生成项目看板：三列拖拽看板 + 任务卡片 + 筛选"),
            new Prototype("p11-report", "报表/统计分析",
                    "生成考勤统计报表：筛选栏、汇总卡、柱状图、明细表、导出按钮"),
            new Prototype("p12-profile", "系统设置/个人中心",
                    "生成个人中心：头像、资料编辑表单、安全设置、通知设置")
    );

    public static void main(String[] args) throws Exception {
        String outDirArg = argValue(args, "--out-dir");
        String outNameArg = argValue(args, "--out-name");
        Path outDir = Path.of(outDirArg != null ? outDirArg
                : "D:\\dev\\ddsoft-oa-service\\evidence\\P2-ACCEPTANCE");
        Files.createDirectories(outDir);
        Path resultFile = outDir.resolve(outNameArg != null ? outNameArg : "generation-prototypes-results.json");

        String onlyArg = argValue(args, "--only");
        String maxTokensArg = argValue(args, "--max-tokens");
        int maxOutputTokens = 16384;
        if (maxTokensArg != null && !maxTokensArg.isBlank()) {
            maxOutputTokens = Integer.parseInt(maxTokensArg.trim());
        }
        List<Prototype> selected = new ArrayList<>();
        if (onlyArg == null || onlyArg.isBlank()) {
            selected.addAll(PROTOTYPES);
        } else {
            List<String> wanted = new ArrayList<>();
            for (String id : onlyArg.split(",")) {
                if (!id.isBlank()) {
                    wanted.add(id.trim());
                }
            }
            for (Prototype p : PROTOTYPES) {
                if (wanted.contains(p.id())) {
                    selected.add(p);
                }
            }
        }

        String apiKey = System.getenv("WORKAI_AI_API_KEY");
        String model = System.getenv("WORKAI_AI_MODEL");
        String baseUrl = System.getenv("WORKAI_AI_BASE_URL");
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = DEFAULT_BASE_URL;
        }
        if (apiKey == null || apiKey.isBlank() || model == null || model.isBlank()) {
            log("status=BLOCKED reason=WORKAI_AI_API_KEY_OR_MODEL_MISSING");
            Map<String, Object> blocked = new LinkedHashMap<>();
            blocked.put("schemaVersion", "studio.ai.generation-prototypes.eval/v1");
            blocked.put("taskId", TASK_ID);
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

        // ---------------- 内存仓储与本地草稿替身（不写 DB，不污染现有项目/页面） ----------------
        StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) -> Optional.empty();
        InMemoryGenerationRepository generationRepository = new InMemoryGenerationRepository();
        List<Map<String, Object>> targetDrafts = new ArrayList<>();
        AtomicLong draftSeq = new AtomicLong(9000);
        StudioAiDraftApplicationService draftService = new StudioAiDraftApplicationService(null, null, null, null) {
            @Override
            public StudioAiDraft createTargetDraft(String tenantId, Long userId, boolean admin, String targetTypeRaw,
                                                   Long projectId, String projectName, String projectType,
                                                   String description, String providerId, String prompt,
                                                   List<DraftPagePlan> pages, List<DraftNavigationEvent> events,
                                                   String templateId, String blockId) {
                return recordTargetDraft(targetTypeRaw, projectId, projectName, prompt, pages, events);
            }

            @Override
            public StudioAiDraft createTargetDraftWithProtocol(String tenantId, Long userId, boolean admin,
                                                               String targetTypeRaw, Long projectId, String projectName,
                                                               String projectType, String description,
                                                               String providerId, String prompt,
                                                               List<DraftPagePlan> pages,
                                                               List<DraftNavigationEvent> events, String templateId,
                                                               String blockId,
                                                               Map<String, GeneratedPageData> pageDataByKey) {
                return recordTargetDraft(targetTypeRaw, projectId, projectName, prompt, pages, events);
            }

            private StudioAiDraft recordTargetDraft(String targetTypeRaw, Long projectId, String projectName,
                                                    String prompt, List<DraftPagePlan> pages,
                                                    List<DraftNavigationEvent> events) {
                long id = draftSeq.incrementAndGet();
                List<Map<String, Object>> pageViews = new ArrayList<>();
                int totalNodes = 0;
                List<DraftPagePlan> safePages = pages == null ? List.of() : pages;
                for (DraftPagePlan page : safePages) {
                    int count = page.nodes() == null ? 0 : page.nodes().size();
                    totalNodes += count;
                    Map<String, Object> view = new LinkedHashMap<>();
                    view.put("key", page.key());
                    view.put("name", page.name());
                    view.put("role", page.role());
                    view.put("nodeCount", count);
                    pageViews.add(view);
                }
                Map<String, Object> preview = new LinkedHashMap<>();
                preview.put("mode", "new-target");
                preview.put("targetType", targetTypeRaw);
                preview.put("projectId", projectId);
                preview.put("projectName", projectName);
                preview.put("pages", pageViews);
                preview.put("events", events == null ? 0 : events.size());
                preview.put("draftId", id);
                String previewJson;
                try {
                    previewJson = M.writeValueAsString(preview);
                } catch (Exception e) {
                    previewJson = "{}";
                }
                Map<String, Object> record = new LinkedHashMap<>();
                record.put("draftId", id);
                record.put("targetType", targetTypeRaw);
                record.put("projectId", projectId);
                record.put("pageCount", pageViews.size());
                record.put("totalNodes", totalNodes);
                record.put("promptChars", prompt == null ? 0 : prompt.length());
                targetDrafts.add(record);
                return new StudioAiDraft()
                        .setId(id)
                        .setProjectId(projectId)
                        .setTargetType(targetTypeRaw)
                        .setStatus("DRAFT")
                        .setPreviewJson(previewJson)
                        .setResultJson("{\"ok\":true}")
                        .setCreateTime(LocalDateTime.now());
            }
        };

        StudioAiGenerationApplicationService service = new StudioAiGenerationApplicationService(
                generationRepository, modelPort, new StrictGenerationValidatorAdapter(), pagePort, draftService,
                record -> { }, new GenerationRunRegistry());

        // ---------------- STUDIO-AI-13 接线：上下文装配 / 提示词版本 / JSON 约束 / 成本预算 ----------------
        ContextProperties contextProperties = new ContextProperties();
        StudioContextAssembler contextAssembler = new StudioContextAssembler(contextProperties);
        PromptVersionRegistry promptVersionRegistry = new PromptVersionRegistry(contextProperties);
        JsonOutputConstraintAssembler constraintAssembler =
                new JsonOutputConstraintAssembler(promptVersionRegistry);
        GenerationCostTracker costTracker = new GenerationCostTracker(contextProperties);
        CostBudgetGuard costBudgetGuard = new CostBudgetGuard(contextProperties);
        service.bindContextAssembler(contextAssembler);
        service.bindPromptVersionRegistry(promptVersionRegistry);
        service.bindJsonOutputConstraintAssembler(constraintAssembler);
        service.bindCostTracking(costTracker, costBudgetGuard);

        // ---------------- 逐原型执行 ----------------
        List<Map<String, Object>> scenarios = new ArrayList<>();
        List<Map<String, Object>> allChecksForAggregate = new ArrayList<>();
        for (Prototype prototype : selected) {
            Map<String, Object> scenario = runPrototype(service, modelPort, targetDrafts,
                    prototype, maxOutputTokens);
            scenarios.add(scenario);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> checks = (List<Map<String, Object>>) scenario.get("checks");
            allChecksForAggregate.addAll(checks);
        }

        // ---------------- 聚合与输出 ----------------
        int passedScenarios = 0;
        int passedChecks = 0;
        int totalPromptTokens = 0;
        int totalCompletionTokens = 0;
        int totalRepairs = 0;
        int totalModelCalls = modelPort.requests.size();
        List<String> failedPrototypes = new ArrayList<>();
        for (Map<String, Object> s : scenarios) {
            if (Boolean.TRUE.equals(s.get("passed"))) {
                passedScenarios++;
            } else {
                failedPrototypes.add(String.valueOf(s.get("id")));
            }
            for (Object c : (List<?>) s.get("checks")) {
                Map<?, ?> check = (Map<?, ?>) c;
                if (Boolean.TRUE.equals(check.get("pass"))) {
                    passedChecks++;
                }
            }
            totalPromptTokens += intOf(s.get("promptTokens"));
            totalCompletionTokens += intOf(s.get("completionTokens"));
            totalRepairs += intOf(s.get("repairCount"));
        }

        Map<String, Object> aggregate = new LinkedHashMap<>();
        aggregate.put("totalPrototypes", scenarios.size());
        aggregate.put("passedPrototypes", passedScenarios);
        aggregate.put("failedPrototypes", failedPrototypes);
        aggregate.put("totalChecks", allChecksForAggregate.size());
        aggregate.put("passedChecks", passedChecks);
        aggregate.put("allChecksPassed", passedScenarios == scenarios.size()
                && passedChecks == allChecksForAggregate.size());
        aggregate.put("modelCalls", totalModelCalls);
        aggregate.put("promptTokens", totalPromptTokens);
        aggregate.put("completionTokens", totalCompletionTokens);
        aggregate.put("totalRepairRounds", totalRepairs);

        Map<String, Object> gatewayInfo = new LinkedHashMap<>();
        gatewayInfo.put("capability", "chat");
        gatewayInfo.put("endpointCode", endpointCode);
        gatewayInfo.put("model", model);
        gatewayInfo.put("baseUrl", baseUrl);
        gatewayInfo.put("apiKeyRef", "env://WORKAI_AI_API_KEY");
        gatewayInfo.put("endpointStatus", "ACTIVE");
        gatewayInfo.put("note", "单个 ACTIVE chat 端点，经真实 ModelGatewayStudioGenerationModelAdapter/WorkAiModelGatewayAdapter/OpenAiCompatibleLlmGateway；密钥不打印不落盘");

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("schemaVersion", "studio.ai.generation-prototypes.eval/v1");
        output.put("taskId", TASK_ID);
        output.put("status", "COMPLETED");
        output.put("generatedAt", OffsetDateTime.now().toString());
        output.put("generator", "evidence/P2-ACCEPTANCE/eval/GenerationPrototypeEvalRunner.java");
        output.put("gateway", gatewayInfo);
        Map<String, Object> prototypeSet = new LinkedHashMap<>();
        prototypeSet.put("source", "规划文档 §3.1 12 类页面原型示例指令");
        prototypeSet.put("tenantId", TENANT);
        prototypeSet.put("testProjectId", TEST_PROJECT_ID);
        prototypeSet.put("targetType", "NEW_PAGE");
        prototypeSet.put("maxOutputTokensRequested", maxOutputTokens);
        prototypeSet.put("onlyFilter", onlyArg);
        prototypeSet.put("persistenceMode", "in-memory repository + local draft stub（不写 DB / 不走 Action Gateway）");
        output.put("prototypeSet", prototypeSet);
        output.put("prototypes", scenarios);
        output.put("aggregate", aggregate);
        List<String> limitations = new ArrayList<>();
        limitations.add("草稿服务与仓储为本地替身（返回 DRAFT 草稿与 previewJson；未写 studio_ai_draft / studio_project / studio_page 表、未走 Action Gateway apply）");
        limitations.add("未对运行中的 Spring 服务做真实 HTTP + PostgreSQL 端到端（评测使用内存仓储，DB 计数前后核对由 P2 集成者在真实库单独执行）");
        limitations.add("12 条指令为规划文档 §3.1 的示例指令（每类 1 条，非 Golden Set 全量 ≥200 条）；真实模型输出受温度 0.2 与上游影响");
        limitations.add("仓库测试集禁止真实 LLM 调用，本 runner 仅作为 evidence 目录下的离线评测入口，不进入 maven 测试");
        output.put("limitations", limitations);

        Files.writeString(resultFile, PRETTY.writeValueAsString(output), StandardCharsets.UTF_8);
        log("prototypes=" + scenarios.size() + " passed=" + passedScenarios + " checks=" + passedChecks
                + "/" + allChecksForAggregate.size() + " modelCalls=" + totalModelCalls
                + " promptTokens=" + totalPromptTokens + " completionTokens=" + totalCompletionTokens
                + " repairs=" + totalRepairs + " resultFile=" + resultFile);
        for (Map<String, Object> s : scenarios) {
            log("prototype=" + s.get("id") + " passed=" + s.get("passed") + " status=" + s.get("status")
                    + " errorCode=" + s.get("errorCode") + " repairCount=" + s.get("repairCount")
                    + " modelCalls=" + s.get("modelCalls") + " nodeCount=" + s.get("nodeCount")
                    + " pageCount=" + s.get("pageCount")
                    + " checks=" + s.get("passedChecks") + "/" + s.get("totalChecks"));
        }
        System.exit(passedScenarios == scenarios.size() ? 0 : 1);
    }

    private static Map<String, Object> runPrototype(StudioAiGenerationApplicationService service,
                                                    RecordingModelPort modelPort,
                                                    List<Map<String, Object>> targetDrafts,
                                                    Prototype prototype,
                                                    int maxOutputTokens) {
        int modelBefore = modelPort.requests.size();
        int draftsBefore = targetDrafts.size();
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunResult result = null;
        RuntimeException thrown = null;
        long start = System.nanoTime();
        String runId = null;
        try {
            GenerationRunCommand command = new GenerationRunCommand(
                    TENANT, USER_ID, false, GenerationIntent.CREATE_PAGE, TEST_PROJECT_ID, null, null,
                    null, null, prototype.prompt(), "{}", "{}", maxOutputTokens, null, null, 180_000L,
                    "NEW_PAGE", null, null, null, null, null);
            result = service.run(command, new GenerationCancelToken(), events::add);
            runId = result.runId();
        } catch (RuntimeException e) {
            thrown = e;
        }
        long durationMs = (System.nanoTime() - start) / 1_000_000L;

        List<StudioGenerationModelPort.GenerateRequest> requests =
                new ArrayList<>(modelPort.requests.subList(modelBefore, modelPort.requests.size()));
        Map<String, Object> draftRecord = targetDrafts.size() > draftsBefore
                ? targetDrafts.get(targetDrafts.size() - 1) : null;

        List<Map<String, Object>> checks = new ArrayList<>();
        check(checks, "runExecuted", thrown == null && result != null,
                thrown == null ? "run returned" : "exception=" + thrown.getClass().getSimpleName());
        if (result == null) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("id", prototype.id());
            s.put("name", prototype.name());
            s.put("prompt", prototype.prompt());
            s.put("passed", false);
            s.put("status", "EXCEPTION");
            s.put("errorCode", "RUNNER_EXCEPTION");
            s.put("repairCount", 0);
            s.put("modelCalls", requests.size());
            s.put("durationMs", durationMs);
            s.put("promptTokens", 0);
            s.put("completionTokens", 0);
            s.put("nodeCount", 0);
            s.put("pageCount", 0);
            s.put("passedChecks", 0);
            s.put("totalChecks", checks.size());
            s.put("checks", checks);
            return s;
        }

        StudioAiGeneration run = result.run();
        GenerationStatus status = result.status();
        String errorCode = result.errorCode();
        String resultSummaryJson = run == null ? null : run.getResultSummaryJson();
        JsonNode summary = null;
        try {
            summary = resultSummaryJson == null || resultSummaryJson.isBlank() ? null : M.readTree(resultSummaryJson);
        } catch (Exception ignored) {
            summary = null;
        }

        boolean succeeded = status == GenerationStatus.SUCCEEDED && errorCode == null;
        int nodeCount = 0;
        if (result.result() != null && result.result().nodes() != null) {
            nodeCount = result.result().nodes().size();
        }
        int pageCount = 0;
        if (summary != null && summary.path("pageCount").isNumber()) {
            pageCount = summary.path("pageCount").asInt();
        }
        if (pageCount == 0 && nodeCount > 0) {
            pageCount = 1;
        }

        check(checks, "runSucceeded", succeeded, "status=" + status + " errorCode=" + errorCode);
        check(checks, "draftCreatedForPreview",
                result.draftId() != null && draftRecord != null
                        && Objects.equals(draftRecord.get("draftId"), result.draftId()),
                "draftId=" + result.draftId());
        boolean previewValid = false;
        int previewPageCount = 0;
        int previewNodeCount = 0;
        if (result.previewJson() != null && !result.previewJson().isBlank()) {
            try {
                JsonNode preview = M.readTree(result.previewJson());
                previewPageCount = preview.path("pages").isArray() ? preview.path("pages").size() : 0;
                for (JsonNode p : preview.path("pages")) {
                    previewNodeCount += p.path("nodeCount").asInt(0);
                }
                previewValid = "new-target".equals(preview.path("mode").asText())
                        && previewPageCount >= 1 && previewNodeCount > 0;
            } catch (Exception ignored) {
                previewValid = false;
            }
        }
        check(checks, "draftPreviewValid", previewValid,
                "pages=" + previewPageCount + " nodes=" + previewNodeCount);
        check(checks, "validationPassed", nodeCount > 0 && pageCount >= 1,
                "nodeCount=" + nodeCount + " pageCount=" + pageCount);
        int repairCount = run == null || run.getRepairCount() == null ? 0 : run.getRepairCount();
        check(checks, "repairWithinLimit", repairCount <= StudioAiGenerationApplicationService.MAX_REPAIR_ROUNDS,
                "repairCount=" + repairCount);

        List<String> names = events.stream().map(GenerationEvent::name).collect(Collectors.toList());
        boolean startedFirst = !names.isEmpty() && "run_started".equals(names.get(0));
        boolean doneLast = !names.isEmpty() && "done".equals(names.get(names.size() - 1));
        boolean orderOk = inOrder(names, "run_started", "plan", "delta", "section", "validation", "diff",
                "draft", "done");
        boolean validationOkEvent = events.stream().anyMatch(e ->
                "validation".equals(e.name()) && Boolean.TRUE.equals(e.data().get("ok")));
        boolean noErrorEvent = names.stream().noneMatch("error"::equals);
        check(checks, "sseEventOrderV2", startedFirst && doneLast && orderOk && validationOkEvent && noErrorEvent,
                "events=" + names);

        JsonNode prompt = summary == null ? null : summary.path("prompt");
        boolean contextInjected = prompt != null
                && "versioned+context".equals(prompt.path("systemPromptSource").asText())
                && !prompt.path("fallbackStatic").asBoolean(true)
                && prompt.path("context").isObject()
                && prompt.path("context").path("totalChars").asInt(0) > 0
                && prompt.path("context").path("withinBudget").asBoolean(false);
        check(checks, "contextWiringActive", contextInjected,
                prompt == null ? "no prompt summary" : prompt.path("systemPromptSource").asText());
        boolean templateVersioned = prompt != null
                && prompt.path("templates").path("system").path("id").asText().equals("studio.generation.system")
                && !prompt.path("templates").path("system").path("version").asText().isEmpty();
        check(checks, "promptVersionedTemplate", templateVersioned,
                prompt == null ? "no prompt summary" : "system=" + prompt.path("templates").path("system").path("id").asText());
        check(checks, "jsonConstraintInjected",
                prompt != null && prompt.path("jsonConstraintInjected").asBoolean(false),
                prompt == null ? "no prompt summary" : "jsonConstraintInjected=" + prompt.path("jsonConstraintInjected").asBoolean());
        boolean modelCallRecorded = !requests.isEmpty()
                && requests.stream().allMatch(r -> r.systemPrompt() != null && !r.systemPrompt().isBlank()
                && r.userPrompt() != null && !r.userPrompt().isBlank());
        check(checks, "modelCallRecorded", modelCallRecorded, "modelCalls=" + requests.size());
        boolean tokensTracked = run != null && run.getPromptTokens() != null && run.getPromptTokens() > 0
                && run.getCompletionTokens() != null && run.getCompletionTokens() >= 0;
        check(checks, "tokensTracked", tokensTracked,
                "promptTokens=" + (run == null ? null : run.getPromptTokens())
                        + " completionTokens=" + (run == null ? null : run.getCompletionTokens()));

        int passedChecks = (int) checks.stream().filter(c -> Boolean.TRUE.equals(c.get("pass"))).count();
        boolean passed = passedChecks == checks.size();

        Map<String, Object> s = new LinkedHashMap<>();
        s.put("id", prototype.id());
        s.put("name", prototype.name());
        s.put("prompt", prototype.prompt());
        s.put("runId", runId);
        s.put("passed", passed);
        s.put("status", status.name());
        s.put("errorCode", errorCode);
        s.put("draftId", result.draftId());
        s.put("repairCount", repairCount);
        s.put("modelCalls", requests.size());
        s.put("durationMs", durationMs);
        s.put("promptTokens", run == null ? 0 : run.getPromptTokens());
        s.put("completionTokens", run == null ? 0 : run.getCompletionTokens());
        s.put("nodeCount", nodeCount);
        s.put("pageCount", pageCount);
        s.put("events", names);
        Map<String, Object> promptChecks = new LinkedHashMap<>();
        promptChecks.put("systemPromptSource", prompt == null ? null : prompt.path("systemPromptSource").asText(null));
        promptChecks.put("contextTotalChars", prompt == null ? null : prompt.path("context").path("totalChars").asInt());
        promptChecks.put("contextWithinBudget", prompt == null ? null : prompt.path("context").path("withinBudget").asBoolean());
        promptChecks.put("jsonConstraintInjected", prompt == null ? null : prompt.path("jsonConstraintInjected").asBoolean());
        promptChecks.put("templates", prompt == null ? null : prompt.path("templates"));
        s.put("promptMeta", promptChecks);
        s.put("budget", summary == null ? null : summary.get("budget"));
        s.put("passedChecks", passedChecks);
        s.put("totalChecks", checks.size());
        s.put("checks", checks);
        log("prototype=" + prototype.id() + " status=" + status + " errorCode=" + errorCode
                + " nodeCount=" + nodeCount + " repairCount=" + repairCount
                + " checks=" + passedChecks + "/" + checks.size());
        return s;
    }

    private record Prototype(String id, String name, String prompt) {
    }

    private static boolean inOrder(List<String> names, String... required) {
        int cursor = 0;
        for (String name : required) {
            int idx = -1;
            for (int i = cursor; i < names.size(); i++) {
                if (name.equals(names.get(i))) {
                    idx = i;
                    break;
                }
            }
            if (idx < 0) {
                return false;
            }
            cursor = idx + 1;
        }
        return true;
    }

    private static void check(List<Map<String, Object>> checks, String name, boolean pass, String detail) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("name", name);
        c.put("pass", pass);
        c.put("detail", detail == null ? "" : detail);
        checks.add(c);
    }

    private static int intOf(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private static String argValue(String[] args, String flag) {
        if (args == null) {
            return null;
        }
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg == null) {
                continue;
            }
            if (flag.equals(arg) && i + 1 < args.length) {
                return args[i + 1];
            }
            if (arg.startsWith(flag + "=")) {
                return arg.substring(flag.length() + 1);
            }
        }
        return null;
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
        System.out.println("[P2-PROTOTYPE EVAL] " + message);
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
                    .filter(r -> status == null || Objects.equals(r.getStatus(), status))
                    .sorted(Comparator.comparing(StudioAiGeneration::getId).reversed())
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        }
    }
}
