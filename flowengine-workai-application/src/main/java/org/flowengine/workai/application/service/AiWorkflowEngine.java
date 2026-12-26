package org.flowengine.workai.application.service;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Approval;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.model.ai.AiModels.ConversationState;
import org.flowengine.workai.domain.model.ai.AiModels.Knowledge;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeChunk;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeDoc;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeHit;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.model.ai.AiModels.Message;
import org.flowengine.workai.domain.model.ai.AiModels.RunStep;
import org.flowengine.workai.domain.model.ai.AiModels.Skill;
import org.flowengine.workai.domain.model.ai.AiModels.Workflow;
import org.flowengine.workai.domain.model.ai.AiModels.WorkflowVersion;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolCall;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.port.PromptResolvePort;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 工作流执行引擎：支持任意多出边并行扇出、公共汇合点合并、条件路由多分支与默认分支。
 * 写工具/人工确认仍会生成审批单并暂停，审批通过后恢复续跑；并行分支内暂不支持挂起类节点。
 * 20261228-chenweihua
 */
@Service
public class AiWorkflowEngine {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final javax.crypto.Mac HMAC;
    static {
        try {
            HMAC = javax.crypto.Mac.getInstance("HmacSHA256");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
    private static final ExecutorService FORK_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();
    private static final int MAX_TOTAL_STEPS = 256;
    private static final int MAX_NODE_VISITS = 32;

    public record WorkflowRun(String status, String content, Long approvalId, String resumeJson, int promptTokens,
                              int completionTokens, String error, List<Map<String, Object>> steps,
                              String nextNodeId, boolean done, String stateJson) {

        public WorkflowRun(String status, String content, Long approvalId, String resumeJson, int promptTokens,
                           int completionTokens, String error) {
            this(status, content, approvalId, resumeJson, promptTokens, completionTokens, error, List.of(), null,
                    !"WAITING_APPROVAL".equals(status), null);
        }
    }

    private record ExecResult(String status, String answer, String last, Long approvalId, String resumeJson,
                              String error, boolean stopped, String pausedNext) {

        static ExecResult success(String answer, String last, boolean stopped) {
            return new ExecResult("SUCCESS", answer, last, null, null, null, stopped, null);
        }

        static ExecResult failed(String error) {
            return new ExecResult("FAILED", "", "", null, null, error, false, null);
        }

        static ExecResult waiting(String content, Long approvalId, String resumeJson) {
            return new ExecResult("WAITING_APPROVAL", "", content, approvalId, resumeJson, null, false, null);
        }

        static ExecResult paused(String answer, String last, String nextNodeId, String stateJson) {
            return new ExecResult("PAUSED", answer, last, null, stateJson, null, false, nextNodeId);
        }
    }

    private record ConversationVarDef(String name, String reducer) {
    }

    private static final class RunCtx {
        final String tenantId;
        final String ip;
        final Long workflowId;
        final Long defaultModelId;
        final String input;
        final Long agentId;
        final String graphJson;
        final String idempotencyKey;
        final CapabilityContext cctx;
        AtomicInteger seq = new AtomicInteger(1);
        final AtomicInteger executed = new AtomicInteger();
        int depth;
        final AtomicLong promptTokens = new AtomicLong();
        final AtomicLong completionTokens = new AtomicLong();
        final Map<String, AtomicInteger> visits = new ConcurrentHashMap<>();
        final Object stepLock = new Object();
        final Map<String, Object> mocks = new LinkedHashMap<>();
        final Map<String, ConversationVarDef> conversationDefs = new LinkedHashMap<>();
        final Map<String, Object> conversationValues = new LinkedHashMap<>();
        int conversationRevision;

        /** 将变量定义与 vars 中基础键/命名空间键同步，显式改写优先，未改动保持当前值 */
        void syncConversationVars(Map<String, Object> vars) {
            if (conversationDefs.isEmpty()) {
                return;
            }
            Map<String, Object> convMap = new LinkedHashMap<>();
            for (Map.Entry<String, ConversationVarDef> entry : conversationDefs.entrySet()) {
                String name = entry.getKey();
                String convKey = "conversation." + name;
                Object prev = conversationValues.get(name);
                Object baseVal = vars.get(name);
                Object convVal = vars.get(convKey);
                boolean baseChanged = !java.util.Objects.equals(baseVal, prev);
                boolean convChanged = !java.util.Objects.equals(convVal, prev);
                Object next = convChanged ? convVal : (baseChanged ? baseVal : prev);
                conversationValues.put(name, next);
                vars.put(name, next);
                vars.put(convKey, next);
                convMap.put(name, next);
            }
            vars.put("conversation", convMap);
        }

        void writeConversationVars(Map<String, Object> vars) {
            Map<String, Object> convMap = new LinkedHashMap<>(conversationValues);
            for (String name : conversationDefs.keySet()) {
                Object value = conversationValues.get(name);
                vars.put(name, value);
                vars.put("conversation." + name, value);
            }
            vars.put("conversation", convMap);
        }

        void copyConversationTo(RunCtx child) {
            child.conversationDefs.putAll(conversationDefs);
            child.conversationValues.putAll(conversationValues);
            child.conversationRevision = conversationRevision;
        }

        RunCtx(String tenantId, Long userId, Long deptId, boolean admin, String ip, Long workflowId,
               String graphJson, Long defaultModelId, String input, Long runId, Long conversationId, Long messageId,
               Long agentId) {
            this(tenantId, userId, deptId, admin, ip, workflowId, graphJson, defaultModelId, input, runId,
                    conversationId, messageId, agentId, null);
        }

        RunCtx(String tenantId, Long userId, Long deptId, boolean admin, String ip, Long workflowId,
               String graphJson, Long defaultModelId, String input, Long runId, Long conversationId, Long messageId,
               Long agentId, String idempotencyKey) {
            this.tenantId = tenantId;
            this.ip = ip;
            this.workflowId = workflowId;
            this.defaultModelId = defaultModelId;
            this.input = input;
            this.agentId = agentId;
            this.graphJson = graphJson;
            this.idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank()
                    ? (runId == null ? null : "run:" + runId) : idempotencyKey;
            this.cctx = new CapabilityContext(tenantId, userId, deptId, admin, ip, runId, conversationId, messageId);
        }

        boolean enter(String nodeId) {
            return visits.computeIfAbsent(nodeId, key -> new AtomicInteger()).incrementAndGet() <= MAX_NODE_VISITS;
        }

        void addTokens(int prompt, int completion) {
            promptTokens.addAndGet(prompt);
            completionTokens.addAndGet(completion);
        }

        void step(String type, String name, String status, String in, String out, int dur, String err) {
            Long runId = cctx.runId();
            if (runId == null) {
                return;
            }
            try {
                synchronized (stepLock) {
                    repo.insertRunStep(tenantId, new RunStep(null, runId, seq.getAndIncrement(), type,
                            name, status, in, out, dur, err, LocalDateTime.now()));
                }
            } catch (Exception ignore) {
                // 步骤记录失败不影响主流程
            }
        }

        private AiChatRepository repo;

        void bind(AiChatRepository chatRepo) {
            this.repo = chatRepo;
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
    private static final int MAX_SUB_DEPTH = 3;

    private final AiModelAgentRepository modelRepo;
    private final AiChatRepository chatRepo;
    private final AiLlmGateway gateway;
    private static final String PROMPT_CODE_WORKFLOW_SYSTEM = "workai.workflow.system";

    private final AiCapabilityExecutor executor;
    private final AiKnowledgeRetriever retriever;
    private final AiContentRepository contentRepo;

    /** D1-12-02 Prompt/Skill 解析 SPI（节点未配置 systemPrompt 时按 code 解析发布版本，缺失则保持原行为并标注回落）。 */
    @Autowired(required = false)
    private ObjectProvider<PromptResolvePort> promptResolveProvider;

    public AiWorkflowEngine(AiModelAgentRepository modelRepo, AiChatRepository chatRepo, AiLlmGateway gateway,
                            AiCapabilityExecutor executor, AiKnowledgeRetriever retriever,
                            AiContentRepository contentRepo) {
        this.modelRepo = modelRepo;
        this.chatRepo = chatRepo;
        this.gateway = gateway;
        this.executor = executor;
        this.retriever = retriever;
        this.contentRepo = contentRepo;
    }

    /** 首次执行入口 */
    public WorkflowRun run(String tenantId, Long userId, Long deptId, boolean admin, String ip, Long workflowId,
                           String graphJson, Long defaultModelId, String input, Long runId, Long conversationId,
                           Long messageId, Long agentId) {
        return run(tenantId, userId, deptId, admin, ip, workflowId, graphJson, defaultModelId, input, runId,
                conversationId, messageId, agentId, null);
    }

    /**
     * 带幂等上下文的运行入口：自动化重试传入同一 runKey，HTTP/MCP 写节点据此派生稳定的
     * Idempotency-Key，保证跨实例/跨重试不会重复执行同一副作用。
     */
    public WorkflowRun run(String tenantId, Long userId, Long deptId, boolean admin, String ip, Long workflowId,
                           String graphJson, Long defaultModelId, String input, Long runId, Long conversationId,
                           Long messageId, Long agentId, String idempotencyKey) {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("input", input == null ? "" : input);
        RunCtx ctx = new RunCtx(tenantId, userId, deptId, admin, ip, workflowId, graphJson, defaultModelId,
                input == null ? "" : input, runId, conversationId, messageId, agentId, idempotencyKey);
        ctx.bind(chatRepo);
        return execute(ctx, graphJson, null, vars, 0);
    }

    /** 单步调试续跑：从 startNodeId 恢复 vars 执行，最多执行 maxSteps 个节点（maxSteps<=0 表示运行到底） */
    public WorkflowRun stepRun(String tenantId, Long userId, Long deptId, boolean admin, String ip, Long workflowId,
                               String graphJson, Long defaultModelId, String input, Long runId, String startNodeId,
                               Map<String, Object> vars, int maxSteps) {
        Map<String, Object> restored = new LinkedHashMap<>(vars == null ? Map.of() : vars);
        restored.putIfAbsent("input", input == null ? "" : input);
        RunCtx ctx = new RunCtx(tenantId, userId, deptId, admin, ip, workflowId, graphJson, defaultModelId,
                input == null ? "" : input, runId, null, null, null);
        ctx.bind(chatRepo);
        return execute(ctx, graphJson, startNodeId, restored, maxSteps);
    }

    /** 审批通过后续跑：resumeJson 保存了图、变量与下一个节点 */
    public WorkflowRun resume(String tenantId, Long userId, Long deptId, String ip, Long runId, Long conversationId,
                              Long messageId, Long agentId, String resumeJson, String approvalResultText) {
        Map<String, Object> state = AiJson.map(resumeJson);
        String graph = AiJson.str(state, "graphJson", "{}");
        Long workflowId = AiJson.longVal(state, "workflowId");
        Long modelId = AiJson.longVal(state, "modelId");
        String input = AiJson.str(state, "input", "");
        String nextNodeId = AiJson.str(state, "nextNodeId", "");
        String pendingNodeId = AiJson.str(state, "pendingNodeId", "");
        Map<String, Object> vars = new LinkedHashMap<>(AiJson.map(AiJson.toJson(state.get("vars"))));
        if (!pendingNodeId.isBlank()) {
            vars.put(pendingNodeId, approvalResultText == null ? "" : approvalResultText);
        }
        RunCtx ctx = new RunCtx(tenantId, userId, deptId, false, ip, workflowId, graph, modelId, input, runId,
                conversationId, messageId, agentId);
        ctx.bind(chatRepo);
        return execute(ctx, graph, nextNodeId, vars, 0);
    }

    private WorkflowRun execute(RunCtx ctx, String graphJson, String startNodeId, Map<String, Object> vars,
                                int maxSteps) {
        ExecResult result;
        try {
            JsonNode root = MAPPER.readTree(graphJson == null || graphJson.isBlank() ? "{}" : graphJson);
            AiWorkflowGraph graph = AiWorkflowGraph.parse(root);
            applyGraphContext(ctx, root, vars);
            if (graph.nodes().isEmpty()) {
                ctx.step("ERROR", "工作流", "FAILED", null, null, 0, "工作流未配置任何节点");
                result = ExecResult.failed("工作流未配置任何节点");
            } else {
                String current = startNodeId;
                if (current == null || current.isBlank()) {
                    current = graph.nodes().values().stream()
                            .filter(n -> "START".equalsIgnoreCase(n.path("type").asText("")))
                            .map(n -> n.path("id").asText("")).findFirst()
                            .orElse(graph.nodes().keySet().iterator().next());
                }
                result = execFlow(ctx, graph, current, vars, null, maxSteps);
            }
        } catch (Exception e) {
            String msg = AiRules.truncate(AiRules.maskSensitive(String.valueOf(e.getMessage())), 300);
            result = ExecResult.failed("工作流执行异常：" + msg);
        }
        persistConversationState(ctx, vars);
        return runView(ctx, result);
    }

    private void applyGraphContext(RunCtx ctx, JsonNode root, Map<String, Object> vars) {
        JsonNode env = root.path("env");
        if (env.isObject() && !env.isEmpty()) {
            Map<String, Object> envMap = new LinkedHashMap<>();
            env.properties().forEach(entry -> {
                Object val = AiWorkflowOps.toJava(entry.getValue());
                envMap.put(entry.getKey(), val);
                vars.putIfAbsent("env." + entry.getKey(), val);
            });
            vars.putIfAbsent("env", envMap);
        }
        ctx.conversationDefs.clear();
        ctx.conversationValues.clear();
        JsonNode convVars = root.path("conversationVariables");
        if (convVars.isArray() && !convVars.isEmpty()) {
            Map<String, Object> saved = new LinkedHashMap<>();
            if (ctx.cctx.conversationId() != null) {
                ConversationState state = chatRepo.findConversationState(ctx.tenantId, ctx.cctx.conversationId());
                if (state != null) {
                    ctx.conversationRevision = state.revision();
                    saved.putAll(AiJson.map(state.variablesJson()));
                }
            }
            Map<String, Object> convMap = new LinkedHashMap<>();
            for (JsonNode cv : convVars) {
                String cvName = cv.path("name").asText("").trim();
                if (cvName.isBlank() || ctx.conversationDefs.containsKey(cvName)) {
                    continue;
                }
                String type = cv.path("type").asText("string").toLowerCase();
                Object def = normalizeConversationDefault(AiWorkflowOps.toJava(cv.path("defaultValue")), type);
                String reducer = cv.path("reducer").asText("LAST_WRITE").toUpperCase();
                if (!List.of("LAST_WRITE", "APPEND", "SUM", "MAX", "MIN", "MERGE").contains(reducer)) {
                    reducer = "LAST_WRITE";
                }
                ctx.conversationDefs.put(cvName, new ConversationVarDef(cvName, reducer));
                Object value = saved.containsKey(cvName) ? saved.get(cvName)
                        : (vars.containsKey(cvName) ? vars.get(cvName) : def);
                ctx.conversationValues.put(cvName, value);
                convMap.put(cvName, value);
            }
            ctx.syncConversationVars(vars);
            vars.put("conversation", convMap);
        }
        Object rawMocks = vars.remove("__mocks");
        ctx.mocks.clear();
        if (rawMocks instanceof Map<?, ?> mm) {
            mm.forEach((k, v) -> {
                if (k != null) {
                    ctx.mocks.put(String.valueOf(k), v);
                }
            });
        } else if (rawMocks instanceof String s && s.trim().startsWith("{")) {
            try {
                JsonNode node = MAPPER.readTree(s);
                node.properties().forEach(e -> ctx.mocks.put(e.getKey(), AiWorkflowOps.toJava(e.getValue())));
            } catch (Exception ignore) {
                // 非法 Mock 配置忽略
            }
        }
    }

    private static Object normalizeConversationDefault(Object raw, String type) {
        if ("number".equals(type)) {
            if (raw instanceof Number n) {
                return n;
            }
            try {
                double d = Double.parseDouble(String.valueOf(raw == null ? "0" : raw).trim());
                return d == Math.rint(d) ? (Object) (long) d : (Object) d;
            } catch (Exception e) {
                return 0L;
            }
        }
        if ("boolean".equals(type)) {
            return raw instanceof Boolean b ? b : "true".equalsIgnoreCase(String.valueOf(raw));
        }
        if ("array".equals(type)) {
            if (raw instanceof List<?> list) {
                return new ArrayList<>(list);
            }
            try {
                JsonNode node = MAPPER.readTree(String.valueOf(raw == null ? "[]" : raw));
                return node.isArray() ? AiWorkflowOps.toJava(node) : new ArrayList<>();
            } catch (Exception e) {
                return new ArrayList<>();
            }
        }
        if ("object".equals(type)) {
            if (raw instanceof Map<?, ?> map) {
                return new LinkedHashMap<>(map);
            }
            try {
                JsonNode node = MAPPER.readTree(String.valueOf(raw == null ? "{}" : raw));
                return node.isObject() ? AiWorkflowOps.toJava(node) : new LinkedHashMap<>();
            } catch (Exception e) {
                return new LinkedHashMap<>();
            }
        }
        return raw == null ? "" : String.valueOf(raw);
    }

    private void persistConversationState(RunCtx ctx, Map<String, Object> vars) {
        if (ctx.cctx.conversationId() == null || ctx.conversationDefs.isEmpty()) {
            return;
        }
        ctx.syncConversationVars(vars);
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                ConversationState current = chatRepo.findConversationState(ctx.tenantId, ctx.cctx.conversationId());
                int revision = current == null ? 0 : current.revision();
                Map<String, Object> merged = current == null ? new LinkedHashMap<>()
                        : new LinkedHashMap<>(AiJson.map(current.variablesJson()));
                merged.putAll(ctx.conversationValues);
                if (chatRepo.saveConversationState(ctx.tenantId, ctx.cctx.conversationId(), revision,
                        AiJson.toJson(merged)) > 0) {
                    ctx.conversationRevision = revision + 1;
                    return;
                }
            } catch (Exception ignore) {
                return;
            }
        }
    }

    private WorkflowRun runView(RunCtx ctx, ExecResult r) {
        int p = (int) ctx.promptTokens.get();
        int c = (int) ctx.completionTokens.get();
        if ("SUCCESS".equals(r.status())) {
            String content = r.answer() == null || r.answer().isBlank() ? r.last() : r.answer();
            return new WorkflowRun("SUCCESS", content == null ? "" : content, null, null, p, c, null);
        }
        if ("WAITING_APPROVAL".equals(r.status())) {
            return new WorkflowRun("WAITING_APPROVAL", r.last(), r.approvalId(), r.resumeJson(), p, c, null);
        }
        if ("PAUSED".equals(r.status())) {
            return new WorkflowRun("PAUSED", r.answer() == null || r.answer().isBlank() ? r.last() : r.answer(),
                    null, null, p, c, null, List.of(), r.pausedNext(), false, r.resumeJson());
        }
        return new WorkflowRun("FAILED", "", null, null, p, c, r.error());
    }

    private record FlowScope(Set<String> allowed, String exitAfter) {
        boolean allows(String id) {
            return allowed == null || allowed.isEmpty() || allowed.contains(id);
        }
    }

    private ExecResult execFlow(RunCtx ctx, AiWorkflowGraph graph, String start, Map<String, Object> vars,
                                String stopAt, int maxSteps) {
        return execFlow(ctx, graph, start, vars, stopAt, maxSteps, null);
    }

    private ExecResult execFlow(RunCtx ctx, AiWorkflowGraph graph, String start, Map<String, Object> vars,
                                String stopAt, int maxSteps, FlowScope scope) {
        String current = start;
        String answer = "";
        String last = "";
        int localExecuted = 0;
        while (current != null && !current.isBlank()) {
            if (scope != null && !scope.allows(current)) {
                return fail(ctx, "节点「" + current + "」不在当前循环体范围内");
            }
            if (stopAt != null && stopAt.equals(current)) {
                return ExecResult.success(answer, last, true);
            }
            if (!ctx.enter(current)) {
                return fail(ctx, "节点执行次数超过上限(" + MAX_NODE_VISITS + ")，请检查是否存在死循环：" + current);
            }
            if (ctx.executed.incrementAndGet() > MAX_TOTAL_STEPS) {
                return fail(ctx, "工作流执行步数超过上限(" + MAX_TOTAL_STEPS + ")，请检查是否存在死循环");
            }
            JsonNode node = graph.node(current);
            if (node == null) {
                return fail(ctx, "找不到节点：" + current);
            }
            String type = node.path("type").asText("").toUpperCase();
            JsonNode config = node.path("config");
            List<AiWorkflowGraph.Edge> out = graph.out(current);
            int attempts = 1;
            if (config.path("retryEnabled").asBoolean(false) && retryable(type)) {
                attempts = Math.max(1, Math.min(5, config.path("retryMaxAttempts").asInt(2)));
            }
            Map<String, Object> before = new LinkedHashMap<>(vars);
            NodeState state = new NodeState(answer, last);
            NodeStep nodeStep = null;
            for (int attempt = 1; attempt <= attempts; attempt++) {
                state = new NodeState(answer, last);
                nodeStep = runNode(ctx, graph, node, type, config, current, out, vars, state, stopAt);
                boolean failed = nodeStep.terminal != null && "FAILED".equals(nodeStep.terminal.status());
                if (!failed || attempt >= attempts) {
                    break;
                }
                vars.clear();
                vars.putAll(before);
                sleepBackoff(config.path("retryBackoffMs").asLong(500));
            }
            answer = state.answer;
            last = state.last;
            applyErrorPolicy(config, current, out, vars, state, nodeStep);
            ctx.syncConversationVars(vars);
            if (nodeStep.terminal != null) {
                return nodeStep.terminal;
            }
            localExecuted++;
            if (scope != null && scope.exitAfter != null && scope.exitAfter.equals(current)) {
                return ExecResult.success(answer, last, false);
            }
            String single = nodeStep.singleTarget;
            if ((single == null || single.isBlank()) && out.size() == 1) {
                single = out.get(0).target();
            }
            if (single != null && !single.isBlank()) {
                current = single;
                if (maxSteps > 0 && localExecuted >= maxSteps) {
                    return pauseState(ctx, answer, last, current, vars);
                }
                continue;
            }
            if (out.isEmpty() || "END".equals(type)) {
                return ExecResult.success(answer, last, false);
            }
            ForkResult fork = runFork(ctx, graph, node, out, vars, state);
            answer = state.answer;
            last = state.last;
            if (fork.failure != null) {
                return fork.failure;
            }
            if (fork.join != null) {
                current = fork.join;
                if (maxSteps > 0 && localExecuted >= maxSteps) {
                    return pauseState(ctx, answer, last, current, vars);
                }
                continue;
            }
            return ExecResult.success(answer, last, false);
        }
        return ExecResult.success(answer, last, false);
    }

    private static final class NodeState {
        String answer;
        String last;

        NodeState(String answer, String last) {
            this.answer = answer;
            this.last = last;
        }
    }

    private static final class NodeStep {
        String singleTarget;
        ExecResult terminal;
    }

    private NodeStep runNode(RunCtx ctx, AiWorkflowGraph graph, JsonNode node, String type, JsonNode config,
                             String current, List<AiWorkflowGraph.Edge> out, Map<String, Object> vars,
                             NodeState state, String stopAt) {
        NodeStep next = new NodeStep();
        String name = text(node, "name", type);
        if (ctx.mocks.containsKey(current)) {
            Object mocked = ctx.mocks.get(current);
            String ms = mocked instanceof String s ? s : AiJson.toJson(mocked);
            Object resolvedMock = mocked;
            if (mocked instanceof String rawMock && (rawMock.trim().startsWith("{") || rawMock.trim().startsWith("["))) {
                try {
                    resolvedMock = AiWorkflowOps.toJava(MAPPER.readTree(rawMock.trim()));
                } catch (Exception ignore) {
                    resolvedMock = mocked;
                }
            }
            state.last = ms;
            vars.put(current, resolvedMock);
            vars.put("last", ms);
            putAlias(config, vars, ms);
            ctx.step(type, name, "SUCCESS", "[MOCK]", AiRules.truncate(AiRules.maskSensitive(ms), 4000), 0, null);
            return next;
        }
        switch (type) {
            case "START" -> {
                ctx.step("START", name, "SUCCESS", null, null, 0, null);
            }
            case "ASSIGN" -> {
                ExecResult assignTerminal = runAssign(ctx, config, name, current, vars, state);
                if (assignTerminal != null) {
                    next.terminal = assignTerminal;
                }
            }
            case "LLM" -> {
                ExecResult llmTerminal = runLlm(ctx, config, name, current, vars, state);
                if (llmTerminal != null) {
                    next.terminal = llmTerminal;
                }
            }
            case "TOOL" -> {
                ExecResult toolTerminal = runTool(ctx, config, current, out, vars, state, stopAt);
                if (toolTerminal != null) {
                    next.terminal = toolTerminal;
                }
            }
            case "KNOWLEDGE" -> {
                long t0 = System.currentTimeMillis();
                List<Long> kbIds = resolveKnowledgeIds(ctx.tenantId, config);
                String query = AiRules.renderTemplate(text(config, "query", "{{input}}"), ctx.input, vars);
                AiContext viewer = new AiContext(ctx.tenantId, ctx.cctx.userId(), ctx.cctx.deptId(), ctx.cctx.admin(),
                        ctx.ip);
                int topK = Math.max(1, Math.min(20, config.path("topK").asInt(4)));
                int maxRewrite = Math.max(1, Math.min(5, config.path("maxRewriteQueries").asInt(3)));
                JsonNode filterNode = AiWorkflowOps.jsonNode(config, "metadataFilters");
                Object metadataFilters = filterNode.isMissingNode() || filterNode.isNull() ? null
                        : AiWorkflowOps.toJava(filterNode);
                boolean matchAll = !"OR".equalsIgnoreCase(text(config, "metadataFilterLogic", "AND"));
                String searchMode = text(config, "searchMode", "hybrid");
                boolean rerank = config.path("rerankEnabled").asBoolean(false);
                List<String> queries = config.path("queryRewriteEnabled").asBoolean(false)
                        ? rewriteQueries(ctx, config, query, maxRewrite) : List.of(query);
                Map<String, KnowledgeHit> merged = new LinkedHashMap<>();
                for (String q : queries) {
                    for (KnowledgeHit h : retriever.retrieveForUser(viewer, kbIds, q, topK,
                            metadataFilters, matchAll, searchMode, rerank)) {
                        String key = h.chunkId() == null ? h.docId() + "|" + h.content().hashCode()
                                : String.valueOf(h.chunkId());
                        KnowledgeHit old = merged.get(key);
                        if (old == null || h.score() > old.score()) {
                            merged.put(key, h);
                        }
                    }
                }
                List<KnowledgeHit> hits = new ArrayList<>(merged.values());
                hits.sort((a, b) -> Double.compare(b.score(), a.score()));
                double threshold = config.path("similarityThreshold").asDouble(0);
                if (threshold > 0) {
                    hits.removeIf(h -> h.score() < threshold);
                }
                if (hits.size() > topK) {
                    hits = new ArrayList<>(hits.subList(0, topK));
                }
                double directThreshold = config.path("directReturnThreshold").asDouble(0);
                if (config.path("directReturnEnabled").asBoolean(false) && !hits.isEmpty()
                        && (directThreshold <= 0 || hits.get(0).score() >= directThreshold)) {
                    String direct = hits.get(0).content() == null ? "" : hits.get(0).content();
                    state.answer = direct;
                    state.last = direct;
                    vars.put(current, direct);
                    vars.put("last", direct);
                    putAlias(config, vars, direct);
                    ctx.step("KNOWLEDGE", name, "SUCCESS", query, AiRules.truncate(direct, 4000),
                            (int) (System.currentTimeMillis() - t0), null);
                    next.terminal = ExecResult.success(direct, direct, false);
                    return next;
                }
                int window = Math.max(0, Math.min(3, config.path("contextWindowChunks").asInt(0)));
                List<String> contexts = window > 0
                        ? retriever.expandContexts(ctx.tenantId, kbIds, hits, window) : null;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < hits.size(); i++) {
                    KnowledgeHit h = hits.get(i);
                    String content = contexts == null ? h.content() : contexts.get(i);
                    sb.append("【").append(h.docName()).append("】")
                            .append(content == null ? "" : content).append("\n\n");
                }
                if (hits.isEmpty() && "REQUIRED".equalsIgnoreCase(text(config, "evidencePolicy", "OPTIONAL"))) {
                    next.terminal = failNode(ctx, "KNOWLEDGE", name, "未检索到满足阈值与过滤条件的知识库证据");
                    return next;
                }
                state.last = sb.toString();
                vars.put(current, state.last);
                putAlias(config, vars, state.last);
                ctx.step("KNOWLEDGE", name, "SUCCESS", query,
                        AiRules.truncate(AiRules.maskSensitive(state.last), 4000),
                        (int) (System.currentTimeMillis() - t0), null);
            }
            case "CONDITION" -> {
                JsonNode groups = AiWorkflowOps.jsonNode(config, "conditionGroups");
                if (!groups.isArray() || groups.isEmpty()) {
                    groups = config.path("groups");
                }
                String defaultRoute = text(config, "defaultRoute", "else");
                AiWorkflowGraph.Edge edge;
                if (groups.isArray() && !groups.isEmpty()) {
                    String route = matchConditionRoute(groups, ctx.input, vars);
                    if (route == null || route.isBlank()) {
                        route = defaultRoute;
                    }
                    vars.put("route", route);
                    vars.put("lastRoute", route);
                    state.last = route;
                    edge = pickRouteEdge(out, route, defaultRoute);
                    if (edge == null) {
                        next.terminal = fail(ctx, "条件节点「" + name + "」未找到路由「" + route + "」对应的分支");
                        return next;
                    }
                    String label = route + " → " + edge.target();
                    ctx.step("CONDITION", name, "SUCCESS", AiRules.truncate(route, 500),
                            AiRules.truncate(label, 500), 0, null);
                    next.singleTarget = edge.target();
                } else {
                    edge = graph.chooseBranch(current,
                            expr -> AiRules.evalCondition(expr, ctx.input, vars));
                    if (edge == null) {
                        edge = pickRouteEdge(out, defaultRoute, defaultRoute);
                    }
                    if (edge == null) {
                        next.terminal = fail(ctx, "条件节点「" + name + "」没有命中任何分支，且未配置默认分支");
                        return next;
                    }
                    String route = edge.isDefault() || edge.condition().isBlank() ? defaultRoute : edge.condition();
                    vars.put("route", route);
                    vars.put("lastRoute", route);
                    state.last = route;
                    String label = edge.isDefault() ? "默认 → " + edge.target() : edge.condition() + " → " + edge.target();
                    ctx.step("CONDITION", name, "SUCCESS", AiRules.truncate(edge.condition(), 500),
                            AiRules.truncate(label, 500), 0, null);
                    next.singleTarget = edge.target();
                }
            }
            case "APPROVAL" -> {
                if (stopAt != null) {
                    next.terminal = fail(ctx, "并行分支内暂不支持人工确认节点：「" + name + "」");
                    return next;
                }
                if (out.size() > 1) {
                    next.terminal = fail(ctx, "人工确认节点暂不支持多路分支：「" + name + "」");
                    return next;
                }
                runApproval(ctx, node, config, current, out, vars, state, next);
            }
            case "ANSWER" -> {
                String rendered = AiRules.renderTemplate(text(config, "template", "{{last}}"), ctx.input, vars);
                state.answer = rendered;
                state.last = rendered;
                vars.put("last", rendered);
                vars.put(current, rendered);
                ctx.step("ANSWER", name, "SUCCESS", null,
                        AiRules.truncate(AiRules.maskSensitive(rendered), 4000), 0, null);
                if (config.path("directAnswer").asBoolean(false)) {
                    next.terminal = ExecResult.success(rendered, rendered, false);
                }
            }
            case "END" -> {
                String tpl = text(config, "template", "");
                if (!tpl.isBlank()) {
                    state.answer = AiRules.renderTemplate(tpl, ctx.input, vars);
                }
                next.terminal = ExecResult.success(state.answer, state.last, false);
            }
            case "INTENT" -> runIntent(ctx, graph, config, name, current, out, vars, state, next);
            case "SKILL" -> next.terminal = runSkill(ctx, config, name, current, vars, state);
            case "USER_INPUT" -> next.terminal = runUserInput(ctx, config, name, current, vars, state);
            case "INTERACTION" -> next.terminal = runInteraction(ctx, config, name, current, vars, state);
            case "PAGE_ACTION" -> next.terminal = runPageAction(ctx, config, name, current, vars, state);
            case "SUB_WORKFLOW" -> next.terminal = runSubWorkflow(ctx, config, name, current, vars, state);
            case "HTTP_REQUEST" -> next.terminal = runHttp(ctx, config, name, current, vars, state);
            case "MCP_CALL" -> next.terminal = runMcp(ctx, config, name, current, vars, state);
            case "KNOWLEDGE_WRITE" -> next.terminal = runKnowledgeWrite(ctx, config, name, current, vars, state);
            case "LOOP" -> next.terminal = runLoop(ctx, graph, config, name, current, vars, state);
            case "PARALLEL" -> {
                String parallelMode = firstNonEmpty(text(config, "parallelMode", ""), text(config, "mode", ""), "STATIC")
                        .toUpperCase();
                if ("DYNAMIC_MAP".equals(parallelMode) && !out.isEmpty()) {
                    ExecResult mapFailure = runParallelMap(ctx, graph, config, name, current, out, vars, state);
                    if (mapFailure != null) {
                        next.terminal = mapFailure;
                        return next;
                    }
                    String joinId = firstNonEmpty(text(config, "parallelJoinNodeId", ""),
                            text(config, "joinNodeId", ""));
                    String entry = out.get(0).target();
                    if (!joinId.isBlank() && !joinId.equals(entry)) {
                        next.singleTarget = joinId;
                    } else {
                        next.terminal = ExecResult.success(state.answer, state.last, false);
                    }
                } else {
                    ctx.step("PARALLEL", name, "SUCCESS", null,
                            out.size() > 1 ? "并行执行 " + out.size() + " 条分支" : "串行通过", 0, null);
                }
            }
            case "VARIABLE_AGGREGATE" -> next.terminal = runAggregate(ctx, config, name, current, vars, state);
            case "LIST_PROCESS" -> next.terminal = runListProcess(ctx, config, name, current, vars, state);
            case "CODE" -> next.terminal = runCode(ctx, config, name, current, vars, state);
            case "FILE_INPUT" -> next.terminal = runFileInput(ctx, config, name, current, vars, state);
            case "FILE_OUTPUT" -> next.terminal = runFileOutput(ctx, config, name, current, vars, state);
            case "DOCUMENT_EXTRACT" -> next.terminal = runExtract(ctx, config, name, current, vars, state, "DOCUMENT_EXTRACT");
            case "PARAM_EXTRACT" -> next.terminal = runExtract(ctx, config, name, current, vars, state, "PARAM_EXTRACT");
            case "TEMPLATE_TRANSFORM" -> next.terminal = runTemplate(ctx, config, name, current, vars, state);
            default -> next.terminal = fail(ctx, "不支持的节点类型：" + type);
        }
        return next;
    }

    private ExecResult runAssign(RunCtx ctx, JsonNode config, String name, String current,
                                 Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        JsonNode ops = AiWorkflowOps.jsonNode(config, "assignOperations");
        String lastValue;
        try {
            if (ops.isArray() && !ops.isEmpty()) {
                for (JsonNode op : ops) {
                    if (!op.isObject()) {
                        continue;
                    }
                    String target = text(op, "target", "");
                    if (target.isBlank()) {
                        target = text(op, "name", "");
                    }
                    if (target.isBlank()) {
                        continue;
                    }
                    applyAssign(vars, target, text(op, "operator", "set"), text(op, "value", ""), ctx.input);
                }
                lastValue = String.valueOf(vars.getOrDefault(current, vars.getOrDefault("last", "")));
            } else {
                String varName = firstNonEmpty(text(config, "name", ""), text(config, "assignName", ""), "var");
                String rendered = renderValue(text(config, "value", "{{last}}"), ctx.input, vars);
                applyAssignValue(vars, varName, text(config, "assignOperator", "set"), rendered);
                lastValue = rendered;
            }
        } catch (RuntimeException e) {
            return failNode(ctx, "ASSIGN", name, "变量赋值失败：" + e.getMessage());
        }
        state.last = lastValue;
        vars.put(current, lastValue);
        vars.put("last", lastValue);
        putAlias(config, vars, lastValue);
        ctx.step("ASSIGN", name, "SUCCESS", text(config, "assignName", "var"),
                AiRules.truncate(AiRules.maskSensitive(lastValue), 2000),
                (int) (System.currentTimeMillis() - t0), null);
        return null;
    }

    private record WorkflowPrompt(String content, Map<String, Object> resolved, boolean fallback, String fallbackReason) {
    }

    private WorkflowPrompt resolveWorkflowSystemPrompt(RunCtx ctx, String nodeName) {
        PromptResolvePort resolver = promptResolveProvider == null ? null : promptResolveProvider.getIfAvailable();
        if (resolver == null) {
            return new WorkflowPrompt(null, null, true, "prompt_resolver_unavailable");
        }
        String bucketKey = "wf:" + (ctx.workflowId == null ? "" : ctx.workflowId)
                + ":u:" + (ctx.cctx.userId() == null ? "anon" : ctx.cctx.userId()) + ":" + nodeName;
        try {
            Map<String, Object> resolved = resolver.resolve(ctx.tenantId, PROMPT_CODE_WORKFLOW_SYSTEM, bucketKey);
            Object contentObj = resolved == null ? null : resolved.get("content");
            String content = contentObj == null ? null : String.valueOf(contentObj);
            if (content != null && !content.isBlank()) {
                return new WorkflowPrompt(content, resolved, false, null);
            }
            return new WorkflowPrompt(null, resolved, true, "no_published_prompt");
        } catch (RuntimeException e) {
            return new WorkflowPrompt(null, null, true, "prompt_resolve_error");
        }
    }

    /** 把解析到的 Prompt 版本/校验和（或回落原因）写入运行记录 RunStep，使调用可追踪。 */
    private void recordWorkflowPromptTrace(RunCtx ctx, String nodeName, WorkflowPrompt wp) {
        try {
            Map<String, Object> trace = new LinkedHashMap<>();
            trace.put("promptCode", PROMPT_CODE_WORKFLOW_SYSTEM);
            trace.put("nodeName", nodeName);
            trace.put("source", wp.fallback() ? "WORKFLOW_CONFIG_FALLBACK" : "REGISTRY");
            if (wp.resolved() != null) {
                trace.put("version", wp.resolved().get("version"));
                trace.put("checksum", wp.resolved().get("checksum"));
            }
            trace.put("fallback", wp.fallback());
            if (wp.fallbackReason() != null) {
                trace.put("fallbackReason", wp.fallbackReason());
            }
            ctx.step("PROMPT", PROMPT_CODE_WORKFLOW_SYSTEM, wp.fallback() ? "FALLBACK" : "SUCCESS",
                    AiJson.toJson(trace), null, 0, null);
        } catch (Exception ignore) {
            // 追踪记录失败不影响主流程
        }
    }

    private static String renderValue(String template, String input, Map<String, Object> vars) {
        String t = template == null ? "" : template;
        if (t.contains("{{")) {
            return AiRules.renderTemplate(t, input, vars);
        }
        return t;
    }

    private static void applyAssign(Map<String, Object> vars, String target, String operator, String value,
                                    String input) {
        String rendered = value.contains("{{") ? AiRules.renderTemplate(value, input == null ? "" : input, vars)
                : value;
        applyAssignValue(vars, target, operator, rendered);
    }

    private static void applyAssignValue(Map<String, Object> vars, String target, String operator, String value) {
        String op = operator == null ? "set" : operator.toLowerCase();
        Object old = vars.get(target);
        switch (op) {
            case "append" -> vars.put(target, (old == null ? "" : String.valueOf(old)) + value);
            case "extend" -> {
                List<Object> list = new ArrayList<>(AiWorkflowOps.asList(old));
                list.addAll(AiWorkflowOps.asList(value));
                vars.put(target, list);
            }
            case "clear" -> vars.put(target, "");
            case "increment" -> vars.put(target, toNumber(old) + toNumber(value));
            case "decrement" -> vars.put(target, toNumber(old) - toNumber(value));
            case "multiply" -> vars.put(target, toNumber(old) * toNumber(value));
            case "divide" -> {
                double divisor = toNumber(value);
                if (divisor == 0) {
                    throw new IllegalArgumentException("赋值操作除数不能为 0");
                }
                vars.put(target, toNumber(old) / divisor);
            }
            default -> vars.put(target, value);
        }
    }

    private ExecResult runLlm(RunCtx ctx, JsonNode config, String name, String current,
                              Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String operation = text(config, "modelOperation", "").toUpperCase();
        if (!operation.isBlank()) {
            return failNode(ctx, "LLM", name, "当前模型网关未启用多模态操作：" + operation);
        }
        JsonNode params = AiWorkflowOps.jsonNode(config, "modelParams");
        int maxTokens = params.path("maxTokens").asInt(config.path("maxTokens").asInt(0));
        double temperature = params.path("temperature").asDouble(config.path("temperature").asDouble(0.7));
        List<ChatMessage> messages = new ArrayList<>();
        String promptSummary = "";
        try {
            if ("messages".equalsIgnoreCase(text(config, "promptMode", "simple"))) {
                JsonNode arr = AiWorkflowOps.jsonNode(config, "messages");
                if (!arr.isArray() || arr.isEmpty()) {
                    return failNode(ctx, "LLM", name, "消息列表不能为空");
                }
                for (JsonNode msg : arr) {
                    String role = text(msg, "role", "user").toLowerCase();
                    String content = AiRules.renderTemplate(text(msg, "content", ""), ctx.input, vars);
                    if ("system".equals(role)) {
                        messages.add(ChatMessage.system(content));
                    } else if ("assistant".equals(role)) {
                        messages.add(ChatMessage.assistant(content, null, null));
                    } else {
                        messages.add(ChatMessage.user(content));
                    }
                }
                promptSummary = "messages(" + arr.size() + ")";
            } else {
                String system = renderValue(text(config, "systemPrompt", ""), ctx.input, vars);
                if (system.isBlank()) {
                    WorkflowPrompt wp = resolveWorkflowSystemPrompt(ctx, name);
                    if (wp.content() != null && !wp.content().isBlank()) {
                        system = wp.content();
                    }
                    recordWorkflowPromptTrace(ctx, name, wp);
                }
                String prompt = renderValue(text(config, "prompt", ""), ctx.input, vars);
                String userPrompt = renderValue(text(config, "userPrompt", ""), ctx.input, vars);
                if (!system.isBlank()) {
                    messages.add(ChatMessage.system(system));
                }
                String userContent = firstNonEmpty(userPrompt, prompt, ctx.input);
                if (system.isBlank()) {
                    userContent = firstNonEmpty(prompt, userPrompt, ctx.input);
                }
                List<String> contextVars = listValues(config, "contextVariables");
                if (!contextVars.isEmpty()) {
                    StringBuilder cb = new StringBuilder();
                    for (String var : contextVars) {
                        Object value = "input".equals(var) ? ctx.input : vars.get(var);
                        if (value != null) {
                            cb.append(var).append("：").append(AiRules.truncate(String.valueOf(value), 4000)).append('\n');
                        }
                    }
                    if (!cb.isEmpty()) {
                        messages.add(ChatMessage.system("可用上下文：\n" + cb));
                    }
                }
                messages.add(ChatMessage.user(userContent));
                promptSummary = userContent;
            }
            if (config.path("memoryEnabled").asBoolean(false)) {
                injectMemory(ctx, messages, config.path("memoryWindowSize").asInt(10));
            }
            if (config.path("visionEnabled").asBoolean(false)) {
                attachVision(config, ctx.input, vars, messages);
            }
            boolean structured = config.path("structuredOutput").asBoolean(false)
                    || "json".equalsIgnoreCase(text(config, "outputFormat", "text"));
            if (structured) {
                String schema = config.path("outputSchema").isMissingNode() ? ""
                        : config.path("outputSchema").toString();
                String sys = "请严格输出合法 JSON" + (schema.isBlank() ? "。" : "，字段结构：" + schema)
                        + (config.path("strictJsonSchema").asBoolean(false)
                                ? "。必须严格遵循字段定义，不得新增、删除或重命名字段。" : "");
                messages.add(0, ChatMessage.system(sys));
            }
            Long mid = config.path("modelId").asLong(0) > 0 ? Long.valueOf(config.path("modelId").asLong())
                    : ctx.defaultModelId;
            ModelConnection conn = resolveConn(ctx.tenantId, mid);
            if (conn == null) {
                return failNode(ctx, "LLM", name, "未配置可用的对话模型");
            }
            int schemaRetries = structured ? Math.max(0, Math.min(5, config.path("schemaRepairRetries").asInt(1))) : 0;
            List<ToolSpec> toolSpecs = resolveAgentTools(ctx, config);
            String content;
            if (!toolSpecs.isEmpty()) {
                int iterations = Math.max(1, Math.min(10, config.path("maxToolIterations").asInt(3)));
                content = callLlmWithTools(ctx, conn, messages, toolSpecs, maxTokens, temperature, iterations,
                        structured, schemaRetries);
            } else {
                content = callLlmMessages(ctx, conn, messages, maxTokens, temperature, structured, schemaRetries);
            }
            state.last = content;
            vars.put(current, content);
            vars.put("last", content);
            putAlias(config, vars, content);
            ctx.step("LLM", name, "SUCCESS", AiRules.maskSensitive(promptSummary),
                    AiRules.maskSensitive(content), (int) (System.currentTimeMillis() - t0), null);
            return null;
        } catch (Exception e) {
            return failNode(ctx, "LLM", name, "模型调用失败：" + AiRules.truncate(e.getMessage(), 200));
        }
    }

    private List<String> rewriteQueries(RunCtx ctx, JsonNode config, String query, int maxRewrite) {
        List<String> out = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            out.add(query);
        }
        Long mid = config.path("queryRewriteModelId").asLong(0) > 0
                ? Long.valueOf(config.path("queryRewriteModelId").asLong()) : ctx.defaultModelId;
        ModelConnection conn = resolveConn(ctx.tenantId, mid);
        if (conn == null || query == null || query.isBlank()) {
            return out;
        }
        try {
            String prompt = "将下面的检索问题改写为" + maxRewrite + "个不同角度、更利于知识库召回的查询语句。"
                    + "每行输出一个查询，不要编号、不要解释。\n原问题：" + AiRules.truncate(query, 2000);
            AiLlmGateway.StreamResult r = gateway.stream(conn, List.of(ChatMessage.user(prompt)), List.of(), 512, 0.3,
                    null);
            ctx.addTokens(r.usage().promptTokens(), r.usage().completionTokens());
            String content = r.content() == null ? "" : r.content();
            for (String line : content.split("\\r?\\n")) {
                String item = line.replaceFirst("^\\s*[-*0-9.、)）]+\\s*", "").trim();
                if (!item.isBlank() && !out.contains(item)) {
                    out.add(item);
                }
                if (out.size() >= maxRewrite) {
                    break;
                }
            }
        } catch (Exception e) {
            ctx.step("KNOWLEDGE", "查询改写", "FAILED", null,
                    "查询改写失败，使用原始查询：" + AiRules.truncate(e.getMessage(), 120), 0, null);
        }
        return out;
    }

    private void injectMemory(RunCtx ctx, List<ChatMessage> messages, int window) {
        if (ctx.cctx.conversationId() == null || window <= 0 || chatRepo == null) {
            return;
        }
        int size = Math.max(2, Math.min(50, window));
        List<Message> rows = chatRepo.listMessages(ctx.tenantId, ctx.cctx.conversationId(), Math.min(100, size * 2 + 4));
        List<ChatMessage> history = new ArrayList<>();
        for (Message row : rows) {
            if (row.id() != null && row.id().equals(ctx.cctx.messageId())) {
                continue;
            }
            String content = row.content();
            if (content == null || content.isBlank()) {
                continue;
            }
            if ("user".equalsIgnoreCase(row.role())) {
                history.add(ChatMessage.user(AiRules.truncate(content, 6000)));
            } else if ("assistant".equalsIgnoreCase(row.role())) {
                history.add(ChatMessage.assistant(AiRules.truncate(content, 6000), null, null));
            }
        }
        if (history.size() > size) {
            history = new ArrayList<>(history.subList(history.size() - size, history.size()));
        }
        int index = 0;
        while (index < messages.size() && "system".equals(messages.get(index).role())) {
            index++;
        }
        messages.addAll(index, history);
    }

    private void attachVision(JsonNode config, String input, Map<String, Object> vars, List<ChatMessage> messages) {
        List<String> images = new ArrayList<>();
        for (String expr : listValues(config, "visionInputs")) {
            String rendered = renderValue(expr, input, vars);
            for (String raw : rendered.split("\\r?\\n")) {
                String item = raw.trim();
                if (item.isBlank()) {
                    continue;
                }
                if (item.startsWith("data:image/") || item.startsWith("http://") || item.startsWith("https://")) {
                    images.add(item);
                } else if (item.length() > 200 && item.matches("[A-Za-z0-9+/=]+")) {
                    images.add("data:image/png;base64," + item);
                }
                if (images.size() >= 8) {
                    break;
                }
            }
        }
        if (images.isEmpty()) {
            return;
        }
        for (int i = messages.size() - 1; i >= 0; i--) {
            if ("user".equals(messages.get(i).role())) {
                messages.set(i, ChatMessage.user(messages.get(i).content(), images));
                return;
            }
        }
        messages.add(ChatMessage.user("请结合图片理解输入。", images));
    }

    private List<ToolSpec> resolveAgentTools(RunCtx ctx, JsonNode config) {
        List<String> codes = listValues(config, "agentTools");
        if (codes.isEmpty()) {
            return List.of();
        }
        List<ToolSpec> specs = new ArrayList<>();
        for (AiCapabilityExecutor.ToolMeta meta : executor.availableTools(ctx.cctx, codes)) {
            specs.add(new ToolSpec(meta.code(), meta.description(), meta.schema()));
        }
        return specs;
    }

    private String callLlmWithTools(RunCtx ctx, ModelConnection conn, List<ChatMessage> messages,
                                    List<ToolSpec> tools, int maxTokens, double temperature, int maxIterations,
                                    boolean structured, int schemaRetries) {
        List<ChatMessage> current = new ArrayList<>(messages);
        String last = "";
        int repairLeft = structured ? schemaRetries : 0;
        int maxTurns = maxIterations + repairLeft;
        for (int turn = 0; turn <= maxTurns; turn++) {
            AiLlmGateway.StreamResult r = gateway.stream(conn, current, tools, maxTokens, temperature, null);
            ctx.addTokens(r.usage().promptTokens(), r.usage().completionTokens());
            last = r.content() == null ? "" : r.content();
            if (r.toolCalls() != null && !r.toolCalls().isEmpty()) {
                if (turn >= maxIterations) {
                    throw new IllegalStateException("工具调用轮次超过上限(" + maxIterations + ")");
                }
                current.add(ChatMessage.assistant(last, r.reasoning(), r.toolCalls()));
                for (ToolCall call : r.toolCalls()) {
                    current.add(ChatMessage.tool(call.id(), executeAgentTool(ctx, call)));
                }
                continue;
            }
            if (!structured || AiWorkflowOps.firstJson(last) != null) {
                return last;
            }
            if (repairLeft <= 0) {
                return last;
            }
            repairLeft--;
            current.add(ChatMessage.assistant(last, null, null));
            current.add(ChatMessage.user("上次输出不是合法 JSON，请仅输出合法 JSON，不要解释。"));
        }
        return last;
    }

    private String executeAgentTool(RunCtx ctx, ToolCall call) {
        AiCapabilityExecutor.ToolMeta meta = executor.findTool(ctx.tenantId, call.name());
        if (meta == null || !meta.enabled()) {
            return "工具不可用：" + call.name();
        }
        Map<String, Object> args = new LinkedHashMap<>();
        try {
            if (call.arguments() != null && !call.arguments().isBlank()) {
                args = AiJson.map(call.arguments());
            }
        } catch (Exception e) {
            return "工具参数不是合法 JSON：" + AiRules.truncate(call.arguments(), 200);
        }
        AiCapabilityExecutor.Outcome outcome = executor.execute(ctx.cctx, meta, args, ctx.agentId, null);
        if ("PENDING_APPROVAL".equals(outcome.status())) {
            throw new IllegalStateException("工具「" + meta.name() + "」需要人工审批，LLM 节点内暂不支持自动审批");
        }
        if ("SUCCESS".equals(outcome.status())) {
            String value = firstNonEmpty(outcome.resultJson(), outcome.text());
            return AiRules.truncate(value, 6000);
        }
        return "工具执行失败：" + AiRules.truncate(outcome.text(), 1000);
    }

    private String callLlmMessages(RunCtx ctx, ModelConnection conn, List<ChatMessage> messages,
                                   int maxTokens, double temperature, boolean structured, int retries) {
        List<ChatMessage> current = new ArrayList<>(messages);
        String lastContent = "";
        for (int attempt = 0; attempt <= retries; attempt++) {
            AiLlmGateway.StreamResult r;
            try {
                r = gateway.stream(conn, current, List.of(), maxTokens, temperature, null);
            } catch (Exception e) {
                throw new IllegalStateException("模型调用失败：" + e.getMessage(), e);
            }
            ctx.addTokens(r.usage().promptTokens(), r.usage().completionTokens());
            lastContent = r.content() == null ? "" : r.content();
            if (!structured || AiWorkflowOps.firstJson(lastContent) != null) {
                return lastContent;
            }
            current = new ArrayList<>(messages);
            current.add(ChatMessage.user("上次输出不是合法 JSON，请仅输出合法 JSON，不要解释。"));
        }
        return lastContent;
    }

    private void runIntent(RunCtx ctx, AiWorkflowGraph graph, JsonNode config, String name, String current,
                           List<AiWorkflowGraph.Edge> out, Map<String, Object> vars, NodeState state, NodeStep next) {
        long t0 = System.currentTimeMillis();
        List<String> labels = new ArrayList<>();
        for (AiWorkflowGraph.Edge edge : out) {
            if (!edge.isDefault() && edge.condition() != null && !edge.condition().isBlank()
                    && !labels.contains(edge.condition())) {
                labels.add(edge.condition());
            }
        }
        JsonNode classes = AiWorkflowOps.jsonNode(config, "intentClasses");
        if (!classes.isArray() || classes.isEmpty()) {
            classes = config.path("classes");
        }
        Map<String, List<String>> classMeta = new LinkedHashMap<>();
        Map<String, String> routeLabels = new LinkedHashMap<>();
        if (classes.isArray()) {
            for (JsonNode item : classes) {
                String route = firstNonEmpty(text(item, "id", ""), text(item, "route", ""), text(item, "label", ""));
                String display = firstNonEmpty(text(item, "label", ""), route);
                if (route.isBlank()) {
                    continue;
                }
                if (!labels.contains(route)) {
                    labels.add(route);
                }
                routeLabels.put(route, display);
                List<String> keywords = new ArrayList<>();
                for (JsonNode kw : item.path("keywords")) {
                    if (!kw.asText("").isBlank()) {
                        keywords.add(kw.asText(""));
                    }
                }
                if (!display.isBlank()) {
                    keywords.add(display);
                }
                String desc = text(item, "description", "");
                if (!desc.isBlank()) {
                    keywords.add(desc);
                }
                classMeta.put(route, keywords);
            }
        }
        String strategy = firstNonEmpty(text(config, "intentStrategy", ""), text(config, "strategy", ""), "HYBRID")
                .toUpperCase();
        String input = AiWorkflowOps.value(firstNonEmpty(text(config, "source", ""),
                text(config, "inputExpression", ""), "{{input}}"), ctx.input, vars);
        String picked = "";
        long cfgModel = config.path("modelId").asLong(0);
        if (cfgModel <= 0) {
            cfgModel = config.path("modelInstanceId").asLong(0);
        }
        Long mid = cfgModel > 0 ? Long.valueOf(cfgModel) : ctx.defaultModelId;
        ModelConnection conn = resolveConn(ctx.tenantId, mid);
        if (!"KEYWORD".equals(strategy) && conn != null && !labels.isEmpty()) {
            String customPrompt = firstNonEmpty(text(config, "intentPrompt", ""), text(config, "llmPrompt", ""));
            List<String> options = new ArrayList<>();
            for (String route : labels) {
                String display = routeLabels.getOrDefault(route, route);
                options.add(display.equals(route) ? route : route + "（" + display + "）");
            }
            String prompt = customPrompt.isBlank()
                    ? "你是意图分类器。只输出 JSON：{\"label\":\"路由ID\",\"confidence\":0到1}，不要解释。\n可选路由："
                            + String.join("、", options) + "\n用户输入：" + AiRules.truncate(input, 4000)
                    : renderValue(customPrompt, ctx.input, vars) + "\n可选路由：" + String.join("、", options)
                            + "\n用户输入：" + AiRules.truncate(input, 4000);
            try {
                JsonNode params = AiWorkflowOps.jsonNode(config, "modelParams");
                int maxTokens = params.path("maxTokens").asInt(128);
                double temp = params.path("temperature").asDouble(0.1);
                AiLlmGateway.StreamResult r = gateway.stream(conn, List.of(ChatMessage.user(prompt)), List.of(),
                        maxTokens, temp, null);
                ctx.addTokens(r.usage().promptTokens(), r.usage().completionTokens());
                String ans = r.content() == null ? "" : r.content().trim();
                double threshold = config.path("confidenceThreshold").asDouble(0);
                JsonNode parsed = AiWorkflowOps.firstJson(ans);
                String label = "";
                double confidence = 1.0;
                if (parsed != null && parsed.isObject()) {
                    label = firstNonEmpty(text(parsed, "label", ""), text(parsed, "route", ""));
                    confidence = parsed.path("confidence").asDouble(1.0);
                } else {
                    label = ans;
                }
                if (threshold > 0 && confidence < threshold) {
                    label = "";
                }
                for (String candidate : labels) {
                    String display = routeLabels.getOrDefault(candidate, candidate);
                    if (!label.isBlank() && (label.equalsIgnoreCase(candidate) || label.equalsIgnoreCase(display)
                            || label.contains(candidate) || label.contains(display))) {
                        picked = candidate;
                        break;
                    }
                }
            } catch (Exception e) {
                ctx.step("INTENT", name, "FAILED", AiRules.truncate(input, 500),
                        "模型分类失败，降级为关键词匹配：" + AiRules.truncate(e.getMessage(), 120), 0, null);
            }
        }
        if (picked.isBlank() && !"LLM".equals(strategy)) {
            for (String label : labels) {
                List<String> keywords = classMeta.getOrDefault(label, List.of(label));
                for (String kw : keywords) {
                    if (!kw.isBlank() && input.toLowerCase().contains(kw.toLowerCase())) {
                        picked = label;
                        break;
                    }
                }
                if (!picked.isBlank()) {
                    break;
                }
            }
        }
        String defaultRoute = firstNonEmpty(text(config, "defaultRoute", ""), "else");
        String route = picked.isBlank() ? defaultRoute : picked;
        AiWorkflowGraph.Edge edge = pickRouteEdge(out, route, defaultRoute);
        if (edge == null) {
            next.terminal = failNode(ctx, "INTENT", name, "意图节点「" + name + "」未能匹配任何分支且未配置默认分支");
            return;
        }
        String label = picked.isBlank() ? "默认" : picked;
        vars.put("intent", label);
        vars.put("route", route);
        vars.put("lastRoute", route);
        state.last = label;
        vars.put(current, label);
        vars.put("last", label);
        putAlias(config, vars, label);
        ctx.step("INTENT", name, "SUCCESS", AiRules.truncate(input, 500),
                label + " → " + edge.target(), (int) (System.currentTimeMillis() - t0), null);
        next.singleTarget = edge.target();
    }

    private ExecResult doneNode(RunCtx ctx, String type, String name, String current, Map<String, Object> vars,
                                NodeState state, String last, String in, long t0) {
        String out = last == null ? "" : last;
        state.last = out;
        vars.put(current, out);
        vars.put("last", out);
        ctx.step(type, name, "SUCCESS", AiRules.truncate(AiRules.maskSensitive(in), 1500),
                AiRules.truncate(AiRules.maskSensitive(out), 4000), (int) (System.currentTimeMillis() - t0), null);
        return null;
    }

    private ExecResult failNode(RunCtx ctx, String type, String name, String message) {
        String msg = AiRules.truncate(AiRules.maskSensitive(message == null ? "节点执行失败" : message), 500);
        ctx.step(type, name, "FAILED", null, msg, 0, msg);
        return ExecResult.failed(msg);
    }

    private static boolean retryable(String type) {
        return List.of("LLM", "KNOWLEDGE", "SKILL", "HTTP_REQUEST", "MCP_CALL", "CODE",
                "DOCUMENT_EXTRACT", "PARAM_EXTRACT", "TEMPLATE_TRANSFORM", "LIST_PROCESS",
                "VARIABLE_AGGREGATE", "FILE_INPUT").contains(type);
    }

    private static void sleepBackoff(long ms) {
        long wait = Math.max(0, Math.min(60000, ms));
        if (wait <= 0) {
            return;
        }
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void applyErrorPolicy(JsonNode config, String current, List<AiWorkflowGraph.Edge> out,
                                         Map<String, Object> vars, NodeState state, NodeStep step) {
        if (step.terminal == null || !"FAILED".equals(step.terminal.status())) {
            return;
        }
        String strategy = text(config, "errorStrategy", "TERMINATE");
        if ("CONTINUE".equalsIgnoreCase(strategy)) {
            String fallback = text(config, "errorDefaultOutput", "");
            state.last = fallback;
            vars.put(current, fallback);
            vars.put("last", fallback);
            step.terminal = null;
            step.singleTarget = out.isEmpty() ? null : out.get(0).target();
        } else if ("FALLBACK".equalsIgnoreCase(strategy)) {
            String target = text(config, "errorFallbackNodeId", "");
            if (!target.isBlank()) {
                step.terminal = null;
                step.singleTarget = target;
            }
        }
    }

    private static void putAlias(JsonNode config, Map<String, Object> vars, String value) {
        String alias = firstNonEmpty(text(config, "outputAlias", ""), text(config, "outputName", ""));
        if (!alias.isBlank()) {
            vars.put(alias, value);
        }
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "";
    }

    private String callLlm(RunCtx ctx, JsonNode config, String system, String user, int maxTokens, double temp) {
        Long mid = config.path("modelId").asLong(0) > 0 ? Long.valueOf(config.path("modelId").asLong())
                : ctx.defaultModelId;
        ModelConnection conn = resolveConn(ctx.tenantId, mid);
        if (conn == null) {
            throw new IllegalStateException("未配置可用的对话模型");
        }
        List<ChatMessage> messages = new ArrayList<>();
        if (system != null && !system.isBlank()) {
            messages.add(ChatMessage.system(system));
        }
        messages.add(ChatMessage.user(user == null ? "" : user));
        AiLlmGateway.StreamResult r = gateway.stream(conn, messages, List.of(), maxTokens, temp, null);
        ctx.addTokens(r.usage().promptTokens(), r.usage().completionTokens());
        return r.content() == null ? "" : r.content();
    }

    private ExecResult runSkill(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                                NodeState state) {
        long t0 = System.currentTimeMillis();
        Long skillId = config.path("skillId").asLong(0);
        if (skillId <= 0) {
            return failNode(ctx, "SKILL", name, "Skill 节点必须选择技能");
        }
        Skill skill = contentRepo.findSkill(ctx.tenantId, skillId);
        if (skill == null) {
            return failNode(ctx, "SKILL", name, "技能不存在或已删除：" + skillId);
        }
        if ("SCRIPT".equalsIgnoreCase(text(config, "skillMode", "AI"))) {
            return failNode(ctx, "SKILL", name, "脚本技能当前未启用安全沙箱执行器，请改用 AI 技能模式");
        }
        String input = AiWorkflowOps.value(text(config, "inputsText", "{{input}}"), ctx.input, vars);
        JsonNode inputsMap = AiWorkflowOps.jsonNode(config, "skillInputs");
        if (inputsMap.isObject() && !inputsMap.isEmpty()) {
            Map<String, Object> mapped = new LinkedHashMap<>();
            inputsMap.properties().forEach(e -> mapped.put(e.getKey(), renderArg(e.getValue(), ctx.input, vars)));
            input = AiJson.toJson(mapped);
        }
        try {
            String system = firstNonEmpty(text(config, "skillPrompt", ""), skill.content());
            String out = callLlm(ctx, config, system, input,
                    config.path("maxTokens").asInt(2048), config.path("temperature").asDouble(0.4));
            putAlias(config, vars, out);
            return doneNode(ctx, "SKILL", name, current, vars, state, out, input, t0);
        } catch (Exception e) {
            return failNode(ctx, "SKILL", name, "技能节点执行失败：" + e.getMessage());
        }
    }

    private ExecResult runUserInput(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                                    NodeState state) {
        long t0 = System.currentTimeMillis();
        String fieldsText = text(config, "fieldsText", "");
        Map<String, Object> values = new LinkedHashMap<>(parseFields(fieldsText, ctx.input, vars));
        Map<String, Object> params = inputParams(ctx.input, vars);
        for (Map.Entry<String, Object> e : params.entrySet()) {
            if (values.containsKey(e.getKey()) || e.getValue() != null) {
                values.put(e.getKey(), e.getValue());
            }
        }
        if (values.isEmpty() && !ctx.input.isBlank()) {
            values.put("input", ctx.input);
        }
        JsonNode schema = AiWorkflowOps.jsonNode(config, "fieldSchema");
        if (schema.isArray()) {
            for (JsonNode field : schema) {
                if (!field.isObject()) {
                    continue;
                }
                String fieldName = text(field, "name", "");
                if (fieldName.isBlank()) {
                    continue;
                }
                Object actual = values.get(fieldName);
                if ((actual == null || String.valueOf(actual).isBlank()) && field.has("defaultValue")) {
                    actual = AiWorkflowOps.toJava(field.path("defaultValue"));
                    values.put(fieldName, actual);
                }
                if (field.path("required").asBoolean(false)
                        && (actual == null || String.valueOf(actual).isBlank())) {
                    return failNode(ctx, "USER_INPUT", name, "缺少必填输入字段：" + fieldName);
                }
            }
        }
        for (Map.Entry<String, Object> e : values.entrySet()) {
            vars.put(e.getKey(), e.getValue());
        }
        String out = AiJson.toJson(values);
        putAlias(config, vars, out);
        return doneNode(ctx, "USER_INPUT", name, current, vars, state, out, fieldsText, t0);
    }

    private ExecResult runInteraction(RunCtx ctx, JsonNode config, String name, String current,
                                      Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String type = text(config, "interactionType", "");
        if (type.isBlank()) {
            type = switch (text(config, "interactionMode", "present").toLowerCase()) {
                case "collect" -> "COLLECT_INPUT";
                case "confirm" -> "CONFIRM_ACTION";
                case "choice" -> "USER_CHOICE";
                default -> "PRESENT_OUTPUT";
            };
        }
        String prompt = AiRules.renderTemplate(text(config, "template", text(config, "prompt", "{{last}}")),
                ctx.input, vars);
        String title = renderValue(text(config, "interactionTitle", ""), ctx.input, vars);
        String message = renderValue(text(config, "interactionMessage", ""), ctx.input, vars);
        String dataExpr = renderValue(text(config, "dataExpression", "{{last}}"), ctx.input, vars);
        Map<String, Object> values = new LinkedHashMap<>(parseFields(text(config, "fieldsText", ""), ctx.input, vars));
        values.putAll(inputParams(ctx.input, vars));
        JsonNode fields = AiWorkflowOps.jsonNode(config, "interactionFields");
        if (fields.isArray()) {
            for (JsonNode field : fields) {
                String fname = text(field, "name", "");
                if (!fname.isBlank() && field.has("defaultValue")) {
                    values.putIfAbsent(fname, AiWorkflowOps.toJava(field.path("defaultValue")));
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", type);
        out.put("mode", text(config, "interactionMode", type.toLowerCase()));
        out.put("title", title);
        out.put("prompt", prompt);
        out.put("message", message);
        out.put("component", text(config, "interactionComponent", "CARD"));
        out.put("readonly", config.path("interactionReadonly").asBoolean(true));
        String protectedAction = text(config, "protectedAction", "");
        if (!protectedAction.isBlank()) {
            out.put("protectedAction", protectedAction);
        }
        JsonNode renderSchema = AiWorkflowOps.jsonNode(config, "renderSchema");
        if (renderSchema.isObject() && !renderSchema.isEmpty()) {
            out.put("renderSchema", AiWorkflowOps.toJava(renderSchema));
        }
        if ("USER_CHOICE".equals(type)) {
            List<Object> options = new ArrayList<>();
            JsonNode optionNodes = AiWorkflowOps.jsonNode(config, "interactionOptions");
            if (optionNodes.isArray()) {
                for (JsonNode option : optionNodes) {
                    options.add(renderArg(option, ctx.input, vars));
                }
            } else {
                for (String line : text(config, "optionsText", "").split("\\n")) {
                    if (!line.isBlank()) {
                        options.add(AiRules.renderTemplate(line.trim(), ctx.input, vars));
                    }
                }
            }
            Map<String, Object> params = inputParams(ctx.input, vars);
            Object chosen = params.getOrDefault("choice", vars.get("choice"));
            if (chosen == null || !containsChoice(options, chosen)) {
                chosen = options.isEmpty() ? prompt : options.get(0);
            }
            out.put("options", options);
            out.put("choice", chosen);
            vars.put("choice", chosen);
        } else if ("CONFIRM_ACTION".equals(type)) {
            Object c = inputParams(ctx.input, vars).getOrDefault("confirmed", vars.get("confirmed"));
            boolean confirmed = c == null || "true".equalsIgnoreCase(String.valueOf(c))
                    || "1".equals(String.valueOf(c)) || "是".equals(String.valueOf(c));
            out.put("confirmed", confirmed);
            JsonNode actions = AiWorkflowOps.jsonNode(config, "interactionActions");
            if (actions.isArray()) {
                out.put("actions", AiWorkflowOps.toJava(actions));
            }
            vars.put("confirmed", confirmed);
        } else if ("COLLECT_INPUT".equals(type) || "REVIEW_EDIT".equals(type)) {
            out.put("values", values);
            if ("REVIEW_EDIT".equals(type)) {
                out.put("data", parseJsonOrText(dataExpr));
                if (fields.isArray()) {
                    out.put("fields", AiWorkflowOps.toJava(fields));
                }
            }
        } else {
            out.put("data", parseJsonOrText(dataExpr));
        }
        String json = AiJson.toJson(out);
        putAlias(config, vars, json);
        return doneNode(ctx, "INTERACTION", name, current, vars, state, json, prompt, t0);
    }

    private static boolean containsChoice(List<Object> options, Object chosen) {
        String c = String.valueOf(chosen);
        for (Object option : options) {
            if (option instanceof Map<?, ?> m) {
                Object v = m.get("value");
                if (v != null && c.equals(String.valueOf(v))) {
                    return true;
                }
            }
            if (option != null && c.equals(String.valueOf(option))) {
                return true;
            }
        }
        return false;
    }

    private ExecResult runPageAction(RunCtx ctx, JsonNode config, String name, String current,
                                     Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String action = AiRules.renderTemplate(text(config, "pageAction", ""), ctx.input, vars);
        if (action.isBlank()) {
            return failNode(ctx, "PAGE_ACTION", name, "页面动作节点必须填写动作名称");
        }
        String payload = AiRules.renderTemplate(text(config, "pageActionPayload", "{}"), ctx.input, vars);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("action", action);
        out.put("title", renderValue(text(config, "pageActionTitle", ""), ctx.input, vars));
        out.put("pageKey", renderValue(text(config, "pageKey", ""), ctx.input, vars));
        out.put("projectCode", renderValue(text(config, "pageProjectCode", ""), ctx.input, vars));
        out.put("routePattern", renderValue(text(config, "pageRoutePattern", ""), ctx.input, vars));
        out.put("confirm", config.path("pageActionConfirm").asBoolean(true));
        out.put("payload", parseJsonOrText(payload));
        JsonNode args = AiWorkflowOps.jsonNode(config, "pageActionArgs");
        if (args.isObject() && !args.isEmpty()) {
            out.put("args", renderArg(args, ctx.input, vars));
        }
        JsonNode metadata = AiWorkflowOps.jsonNode(config, "pageActionMetadata");
        if (metadata.isObject() && !metadata.isEmpty()) {
            out.put("metadata", AiWorkflowOps.toJava(metadata));
        }
        String json = AiJson.toJson(out);
        vars.put("page_action", json);
        putAlias(config, vars, json);
        return doneNode(ctx, "PAGE_ACTION", name, current, vars, state, json, action, t0);
    }

    private ExecResult runSubWorkflow(RunCtx ctx, JsonNode config, String name, String current,
                                      Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        Long subId = config.path("subWorkflowId").asLong(0);
        if (subId <= 0) {
            return failNode(ctx, "SUB_WORKFLOW", name, "子流程节点必须选择工作流");
        }
        if (ctx.depth >= MAX_SUB_DEPTH) {
            return failNode(ctx, "SUB_WORKFLOW", name, "子流程嵌套层级超过上限(" + MAX_SUB_DEPTH + ")");
        }
        Workflow sub = contentRepo.findWorkflow(ctx.tenantId, subId);
        if (sub == null) {
            return failNode(ctx, "SUB_WORKFLOW", name, "子流程不存在或已删除：" + subId);
        }
        String subGraphJson = sub.graphJson();
        Long subModelId = sub.modelId();
        String versionRef = text(config, "subWorkflowVersion", "").trim();
        if (!versionRef.isBlank()) {
            WorkflowVersion chosen = null;
            try {
                long refNum = Long.parseLong(versionRef);
                for (WorkflowVersion v : contentRepo.listWorkflowVersions(ctx.tenantId, subId)) {
                    if (v.id() == refNum || v.versionNo() == refNum) {
                        chosen = v;
                        break;
                    }
                }
            } catch (NumberFormatException e) {
                return failNode(ctx, "SUB_WORKFLOW", name, "子流程版本格式非法：" + versionRef);
            }
            if (chosen == null) {
                return failNode(ctx, "SUB_WORKFLOW", name, "未找到子流程版本：" + versionRef);
            }
            subGraphJson = chosen.graphJson();
            subModelId = chosen.modelId();
        }
        String subInput = AiWorkflowOps.value(text(config, "inputsText", "{{input}}"), ctx.input, vars);
        Map<String, Object> subVars = new LinkedHashMap<>();
        subVars.put("input", subInput);
        subVars.putAll(inputParams(subInput, vars));
        subVars.putAll(AiWorkflowOps.pairs(text(config, "subInputsText", ""), ctx.input, vars));
        RunCtx child = new RunCtx(ctx.tenantId, ctx.cctx.userId(), ctx.cctx.deptId(), ctx.cctx.admin(), ctx.ip,
                subId, subGraphJson, subModelId, subInput, ctx.cctx.runId(), ctx.cctx.conversationId(),
                ctx.cctx.messageId(), ctx.agentId, scopedKey(ctx, "sub:" + subId + ":" + current));
        child.seq = ctx.seq;
        child.depth = ctx.depth + 1;
        child.bind(chatRepo);
        try {
            JsonNode subRoot = MAPPER.readTree(subGraphJson == null || subGraphJson.isBlank()
                    ? "{}" : subGraphJson);
            AiWorkflowGraph subGraph = AiWorkflowGraph.parse(subRoot);
            String start = subGraph.nodes().values().stream()
                    .filter(n -> "START".equalsIgnoreCase(n.path("type").asText("")))
                    .map(n -> n.path("id").asText("")).findFirst().orElse(null);
            ExecResult r = execFlow(child, subGraph, start, subVars, null, 0);
            ctx.addTokens((int) child.promptTokens.get(), (int) child.completionTokens.get());
            if ("WAITING_APPROVAL".equals(r.status()) || "PAUSED".equals(r.status())) {
                return failNode(ctx, "SUB_WORKFLOW", name,
                        "子流程执行到等待人工确认/用户输入节点，当前引擎暂不支持跨流程嵌套挂起恢复");
            }
            if (!"SUCCESS".equals(r.status())) {
                return failNode(ctx, "SUB_WORKFLOW", name, "子流程执行失败：" + (r.error() == null ? r.status() : r.error()));
            }
            String out = r.answer() == null || r.answer().isBlank() ? r.last() : r.answer();
            putAlias(config, vars, out);
            return doneNode(ctx, "SUB_WORKFLOW", name, current, vars, state, out, subInput, t0);
        } catch (Exception e) {
            return failNode(ctx, "SUB_WORKFLOW", name, "子流程执行异常：" + e.getMessage());
        }
    }

    private static String scopedKey(RunCtx ctx, String scope) {
        String base = ctx.idempotencyKey == null || ctx.idempotencyKey.isBlank()
                ? "wf:" + (ctx.workflowId == null ? "0" : ctx.workflowId) : ctx.idempotencyKey;
        String key = scope == null || scope.isBlank() ? base : base + ":" + scope;
        return AiRules.truncate(key, 512);
    }

    /** 把运行级幂等上下文派生为对外传输的固定长度键，同一次执行内的节点重试保持一致 */
    private static String idempotencyToken(RunCtx ctx, String nodeId) {
        String base = ctx.idempotencyKey == null || ctx.idempotencyKey.isBlank()
                ? "wf:" + (ctx.workflowId == null ? "0" : ctx.workflowId) : ctx.idempotencyKey;
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest((base + "|" + nodeId).getBytes(StandardCharsets.UTF_8));
            return "wa-" + java.util.HexFormat.of().formatHex(digest, 0, 16);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean hasHeader(Map<String, String> headers, String name) {
        return headers.keySet().stream().anyMatch(k -> k.equalsIgnoreCase(name));
    }

    private ExecResult runHttp(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                               NodeState state) {
        long t0 = System.currentTimeMillis();
        String method = text(config, "httpMethod", "GET").toUpperCase();
        if (!List.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(method)) {
            return failNode(ctx, "HTTP_REQUEST", name, "不支持的 HTTP 方法：" + method);
        }
        String url = AiRules.renderTemplate(text(config, "httpUrl", ""), ctx.input, vars);
        String bodyType = text(config, "httpBodyType", "json").toLowerCase();
        String body = "none".equals(bodyType) ? "" : AiRules.renderTemplate(text(config, "httpBody", ""), ctx.input, vars);
        if (("form-urlencoded".equals(bodyType) || "form-data".equals(bodyType)) && !body.isBlank()) {
            body = toFormBody(body, ctx.input, vars);
        }
        Map<String, Object> query = AiWorkflowOps.pairs(text(config, "httpQueryParams", ""), ctx.input, vars);
        if (!query.isEmpty()) {
            StringBuilder qs = new StringBuilder();
            query.forEach((k, v) -> {
                if (!qs.isEmpty()) {
                    qs.append('&');
                }
                qs.append(k).append('=').append(java.net.URLEncoder.encode(String.valueOf(v), StandardCharsets.UTF_8));
            });
            url = url + (url.contains("?") ? "&" : "?") + qs;
        }
        long timeout = config.path("httpTimeoutMs").asLong(0);
        if (timeout <= 0) {
            timeout = config.path("timeoutMs").asLong(0);
        }
        timeout = timeout <= 0 ? 30000 : Math.min(120000, timeout);
        try {
            URI uri = AiWorkflowOps.safeHttpUri(url);
            String finalUrl = url;
            if ("GET".equals(method) && !body.isBlank()) {
                finalUrl = url + (url.contains("?") ? "&" : "?") + body.trim();
                uri = AiWorkflowOps.safeHttpUri(finalUrl);
            }
            HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(timeout));
            Map<String, String> headers = parseHeaders(text(config, "httpHeaders", ""), ctx.input, vars);
            String credentialRef = text(config, "httpCredentialRef", "");
            if (!credentialRef.isBlank() && headers.keySet().stream().noneMatch(k -> k.equalsIgnoreCase("Authorization"))) {
                headers.put("X-Credential-Ref", credentialRef);
            }
            // 写方法重试/自动化重试统一携带稳定幂等键，下游支持 Idempotency-Key 即可去重
            if (!"GET".equals(method) && !hasHeader(headers, "Idempotency-Key")) {
                String token = idempotencyToken(ctx, "http:" + current);
                if (token != null) {
                    headers.put("Idempotency-Key", token);
                }
            }
            headers.forEach(b::header);
            HttpRequest.BodyPublisher pub = "GET".equals(method) || body.isBlank()
                    ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
            if (!headers.containsKey("Content-Type") && !headers.containsKey("content-type") && !"GET".equals(method)) {
                String contentType = "form-urlencoded".equals(bodyType) ? "application/x-www-form-urlencoded"
                        : "form-data".equals(bodyType) ? "multipart/form-data" : "application/json; charset=utf-8";
                b.header("Content-Type", contentType);
            }
            HttpRequest req = b.method(method, pub).build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String respBody = resp.body() == null ? "" : AiRules.truncate(resp.body(), 12000);
            if (resp.statusCode() >= 400) {
                String detail = respBody.isBlank() ? "上游未返回错误详情" : AiRules.truncate(respBody, 500);
                return failNode(ctx, "HTTP_REQUEST", name, "HTTP " + resp.statusCode() + "：" + detail);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", resp.statusCode());
            out.put("body", parseJsonOrText(respBody));
            String json = AiJson.toJson(out);
            putAlias(config, vars, json);
            return doneNode(ctx, "HTTP_REQUEST", name, current, vars, state, json, method + " " + url, t0);
        } catch (Exception e) {
            return failNode(ctx, "HTTP_REQUEST", name, "接口请求失败：" + e.getMessage());
        }
    }

    private static String toFormBody(String raw, String input, Map<String, Object> vars) {
        Map<String, Object> pairs = AiWorkflowOps.pairs(raw, input, vars);
        if (pairs.isEmpty()) {
            return raw;
        }
        StringBuilder sb = new StringBuilder();
        pairs.forEach((k, v) -> {
            if (!sb.isEmpty()) {
                sb.append('&');
            }
            sb.append(k).append('=').append(v);
        });
        return sb.toString();
    }

    private ExecResult runMcp(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                              NodeState state) {
        long t0 = System.currentTimeMillis();
        String url = AiRules.renderTemplate(text(config, "mcpUrl", ""), ctx.input, vars);
        if (url.isBlank()) {
            String ref = text(config, "mcpServerRef", "");
            if (ref.startsWith("http://") || ref.startsWith("https://")) {
                url = ref;
            }
        }
        String tool = text(config, "mcpTool", "");
        if (tool.isBlank()) {
            return failNode(ctx, "MCP_CALL", name, "MCP 节点必须填写工具名");
        }
        if (url.isBlank()) {
            return failNode(ctx, "MCP_CALL", name, "MCP 节点必须填写服务地址");
        }
        long mcpTimeout = config.path("mcpTimeoutMs").asLong(0);
        if (mcpTimeout <= 0) {
            mcpTimeout = config.path("timeoutMs").asLong(0);
        }
        mcpTimeout = mcpTimeout <= 0 ? 20000 : Math.min(120000, mcpTimeout);
        try {
            URI uri = AiWorkflowOps.safeHttpUri(url);
            Object args = renderToolArgs(AiWorkflowOps.jsonNode(config, "mcpArgs"), ctx.input, vars);
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("name", tool);
            params.put("arguments", args);
            Map<String, Object> rpc = new LinkedHashMap<>();
            rpc.put("jsonrpc", "2.0");
            rpc.put("id", 1);
            rpc.put("method", "tools/call");
            rpc.put("params", params);
            HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(mcpTimeout))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json, text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(AiJson.toJson(rpc), StandardCharsets.UTF_8));
            Map<String, String> headers = parseHeaders(text(config, "httpHeaders", ""), ctx.input, vars);
            if (!hasHeader(headers, "Idempotency-Key")) {
                String token = idempotencyToken(ctx, "mcp:" + current + ":" + tool);
                if (token != null) {
                    headers.put("Idempotency-Key", token);
                }
            }
            headers.forEach(b::header);
            String credentialRef = text(config, "mcpCredentialRef", "");
            if (!credentialRef.isBlank()) {
                b.header("X-Credential-Ref", credentialRef);
            }
            HttpResponse<String> resp = HTTP.send(b.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String body = resp.body() == null ? "" : resp.body();
            if (resp.statusCode() >= 400) {
                return failNode(ctx, "MCP_CALL", name, "MCP HTTP " + resp.statusCode() + "：" + AiRules.truncate(body, 300));
            }
            JsonNode node = MAPPER.readTree(stripSse(body));
            if (!node.path("error").isMissingNode() && !node.path("error").isNull()) {
                return failNode(ctx, "MCP_CALL", name, "MCP 错误：" + node.path("error").toString());
            }
            JsonNode result = node.has("result") ? node.path("result") : node;
            String textOut = mcpText(result);
            putAlias(config, vars, textOut);
            return doneNode(ctx, "MCP_CALL", name, current, vars, state, textOut, tool, t0);
        } catch (Exception e) {
            return failNode(ctx, "MCP_CALL", name, "MCP 调用失败：" + e.getMessage());
        }
    }

    private List<Long> resolveKnowledgeIds(String tenantId, JsonNode config) {
        List<Long> ids = new ArrayList<>();
        for (JsonNode id : config.path("kbIds")) {
            if (id.asLong(0) > 0) {
                ids.add(id.asLong());
            }
        }
        if (ids.isEmpty()) {
            JsonNode codes = config.path("knowledgeBaseCodes");
            if (codes.isArray()) {
                for (JsonNode c : codes) {
                    Long id = resolveKnowledgeIdByCode(tenantId, c.asText(""));
                    if (id > 0 && !ids.contains(id)) {
                        ids.add(id);
                    }
                }
            } else if (codes.isTextual()) {
                for (String c : codes.asText("").split("[,，\\n]")) {
                    Long id = resolveKnowledgeIdByCode(tenantId, c.trim());
                    if (id > 0 && !ids.contains(id)) {
                        ids.add(id);
                    }
                }
            }
            if (ids.isEmpty()) {
                Long single = resolveKnowledgeIdByCode(tenantId, text(config, "knowledgeBaseCode", ""));
                if (single > 0) {
                    ids.add(single);
                }
            }
        }
        return ids;
    }

    private Long resolveKnowledgeIdByCode(String tenantId, String code) {
        if (code == null || code.isBlank()) {
            return 0L;
        }
        String key = code.trim();
        try {
            long numeric = Long.parseLong(key);
            if (numeric > 0) {
                return numeric;
            }
        } catch (NumberFormatException ignore) {
            // 按名称匹配
        }
        for (Knowledge kb : contentRepo.listKnowledge(tenantId)) {
            if (key.equals(kb.name()) || key.equalsIgnoreCase(String.valueOf(kb.id()))) {
                return kb.id();
            }
        }
        return 0L;
    }

    private ExecResult runKnowledgeWrite(RunCtx ctx, JsonNode config, String name, String current,
                                         Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        Long kbId = config.path("kbId").asLong(0);
        if (kbId <= 0) {
            kbId = config.path("writeKbId").asLong(0);
        }
        if (kbId <= 0) {
            String kbCode = firstNonEmpty(text(config, "knowledgeBaseCode", ""),
                    text(config, "knowledgeBaseId", ""));
            kbId = resolveKnowledgeIdByCode(ctx.tenantId, kbCode);
        }
        if (kbId <= 0) {
            return failNode(ctx, "KNOWLEDGE_WRITE", name, "知识写入节点必须选择知识库");
        }
        Knowledge kb = contentRepo.findKnowledge(ctx.tenantId, kbId);
        if (kb == null) {
            return failNode(ctx, "KNOWLEDGE_WRITE", name, "知识库不存在或已删除：" + kbId);
        }
        String title = AiRules.renderTemplate(firstNonEmpty(text(config, "writeTitle", ""),
                text(config, "titleExpression", ""), "工作流写入文档"), ctx.input, vars);
        String content = AiWorkflowOps.value(firstNonEmpty(text(config, "writeContent", ""),
                text(config, "contentExpression", ""), "{{last}}"), ctx.input, vars);
        if (content.isBlank()) {
            return failNode(ctx, "KNOWLEDGE_WRITE", name, "写入内容为空");
        }
        content = AiRules.truncate(content, 100000);
        try {
            final String finalContent = content;
            KnowledgeDoc doc = contentRepo.insertDoc(ctx.tenantId, ctx.cctx.userId(),
                    new KnowledgeDoc(null, kbId, AiRules.truncate(title, 200), "TEXT", "workflow:" + ctx.workflowId,
                            null, finalContent, 0, 0, "PENDING", null, LocalDateTime.now()));
            List<String> parts = AiRules.splitChunks(finalContent, kb.chunkSize(), kb.chunkOverlap());
            List<KnowledgeChunk> chunks = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                chunks.add(new KnowledgeChunk(AiIds.next(), kbId, doc.id(), i, parts.get(i), parts.get(i).length(), null));
            }
            boolean draft = "draft".equalsIgnoreCase(firstNonEmpty(text(config, "writeMode", ""),
                    text(config, "mode", "publish")));
            List<String> tags = new ArrayList<>();
            JsonNode tagNodes = config.path("writeTags");
            if (!tagNodes.isArray() || tagNodes.isEmpty()) {
                tagNodes = config.path("tags");
            }
            if (tagNodes.isTextual()) {
                for (String t : tagNodes.asText("").split("[,，\\n]")) {
                    if (!t.isBlank()) {
                        tags.add(t.trim());
                    }
                }
            } else {
                for (JsonNode tag : tagNodes) {
                    if (!tag.asText("").isBlank()) {
                        tags.add(tag.asText(""));
                    }
                }
            }
            if (!chunks.isEmpty()) {
                contentRepo.insertChunks(ctx.tenantId, chunks);
                if (!draft) {
                    retriever.embedIfConfigured(ctx.tenantId, kb, chunks);
                }
            }
            contentRepo.finishDocIngest(ctx.tenantId, doc.id(), finalContent.length(), chunks.size(),
                    draft ? "DRAFT" : "READY", null);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("docId", String.valueOf(doc.id()));
            out.put("kbId", String.valueOf(kbId));
            out.put("chunkCount", chunks.size());
            out.put("title", AiRules.truncate(title, 200));
            out.put("mode", draft ? "draft" : "publish");
            if (!tags.isEmpty()) {
                out.put("tags", tags);
            }
            String json = AiJson.toJson(out);
            vars.put("docId", doc.id());
            putAlias(config, vars, json);
            return doneNode(ctx, "KNOWLEDGE_WRITE", name, current, vars, state, json, title, t0);
        } catch (Exception e) {
            return failNode(ctx, "KNOWLEDGE_WRITE", name, "知识写入失败：" + e.getMessage());
        }
    }

    private ExecResult runLoop(RunCtx ctx, AiWorkflowGraph graph, JsonNode config, String name, String current,
                               Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String mode = text(config, "loopMode", "FOREACH").toUpperCase();
        boolean whileMode = "WHILE".equals(mode);
        int max = Math.max(1, Math.min(50, config.path("loopMax").asInt(20)));
        List<Object> items = new ArrayList<>();
        if (!whileMode) {
            items = AiWorkflowOps.asList(AiWorkflowOps.raw(text(config, "loopItems", "{{last}}"), ctx.input, vars));
            if (items.size() > max) {
                items = new ArrayList<>(items.subList(0, max));
            }
        }
        JsonNode loopVars = AiWorkflowOps.jsonNode(config, "loopVariables");
        if (loopVars.isArray()) {
            for (JsonNode lv : loopVars) {
                String lvName = text(lv, "name", "");
                if (!lvName.isBlank() && lv.has("initial")) {
                    vars.put(lvName, AiWorkflowOps.toJava(lv.path("initial")));
                }
            }
        }
        String itemAlias = firstNonEmpty(text(config, "loopItemAlias", ""), text(config, "itemAlias", ""), "item");
        String indexAlias = firstNonEmpty(text(config, "loopIndexAlias", ""), text(config, "indexAlias", ""), "index");
        String outputAlias = firstNonEmpty(text(config, "loopOutputAlias", ""), text(config, "outputAlias", ""),
                "items");
        String bodyOutput = firstNonEmpty(text(config, "loopBodyOutput", ""), text(config, "bodyOutput", ""));
        String errorMode = firstNonEmpty(text(config, "loopErrorMode", ""), text(config, "errorMode", ""), "TERMINATE")
                .toUpperCase();
        String bodyEntry = firstNonEmpty(text(config, "loopBodyEntry", ""), text(config, "bodyEntry", ""));
        String bodyExit = firstNonEmpty(text(config, "loopBodyExit", ""), text(config, "bodyExit", ""));
        if (!bodyEntry.isBlank() || !bodyExit.isBlank()) {
            return runInlineLoop(ctx, graph, config, name, current, vars, state,
                    new LoopSpec(t0, whileMode, max, items, itemAlias, indexAlias, outputAlias, bodyOutput, errorMode,
                            bodyEntry, bodyExit));
        }
        Long subId = config.path("subWorkflowId").asLong(0);
        List<Object> outputs = new ArrayList<>();
        if (subId > 0) {
            Workflow sub = contentRepo.findWorkflow(ctx.tenantId, subId);
            if (sub == null) {
                return failNode(ctx, "LOOP", name, "循环子流程不存在：" + subId);
            }
            if (ctx.depth >= MAX_SUB_DEPTH) {
                return failNode(ctx, "LOOP", name, "子流程嵌套层级超过上限");
            }
            int total = whileMode ? max : items.size();
            for (int i = 0; i < total; i++) {
                if (i > 0 && shouldBreak(config, ctx.input, vars)) {
                    break;
                }
                Object item = whileMode ? (outputs.isEmpty() ? AiWorkflowOps.raw(text(config, "loopItems", "{{last}}"),
                        ctx.input, vars) : outputs.get(outputs.size() - 1)) : items.get(i);
                vars.put("item", item);
                vars.put("index", i);
                vars.put(itemAlias, item);
                vars.put(indexAlias, i);
                Map<String, Object> subVars = new LinkedHashMap<>();
                String itemText = item instanceof String s ? s : AiJson.toJson(item);
                subVars.put("input", itemText);
                subVars.put("item", item);
                subVars.put("index", i);
                subVars.put(itemAlias, item);
                subVars.put(indexAlias, i);
                RunCtx child = new RunCtx(ctx.tenantId, ctx.cctx.userId(), ctx.cctx.deptId(), ctx.cctx.admin(),
                        ctx.ip, subId, sub.graphJson(), sub.modelId(), itemText, ctx.cctx.runId(),
                        ctx.cctx.conversationId(), ctx.cctx.messageId(), ctx.agentId,
                        scopedKey(ctx, "loop:" + current + ":" + i + ":" + subId));
                child.seq = ctx.seq;
                child.depth = ctx.depth + 1;
                child.bind(chatRepo);
                try {
                    AiWorkflowGraph sg = AiWorkflowGraph.parse(MAPPER.readTree(sub.graphJson()));
                    String start = sg.nodes().values().stream()
                            .filter(n -> "START".equalsIgnoreCase(n.path("type").asText("")))
                            .map(n -> n.path("id").asText("")).findFirst().orElse(null);
                    ExecResult r = execFlow(child, sg, start, subVars, null, 0);
                    ctx.addTokens((int) child.promptTokens.get(), (int) child.completionTokens.get());
                    if (!"SUCCESS".equals(r.status())) {
                        String err = "循环第 " + (i + 1) + " 项执行失败："
                                + (r.error() == null ? r.status() : r.error());
                        if ("SKIP".equals(errorMode)) {
                            outputs.add("");
                            continue;
                        }
                        if ("KEEP".equals(errorMode)) {
                            outputs.add("ERROR: " + err);
                            continue;
                        }
                        return failNode(ctx, "LOOP", name, err);
                    }
                    String val = r.answer() == null || r.answer().isBlank() ? r.last() : r.answer();
                    outputs.add(val);
                    if (!bodyOutput.isBlank()) {
                        vars.put(bodyOutput, val);
                    }
                } catch (Exception e) {
                    if ("SKIP".equals(errorMode)) {
                        outputs.add("");
                        continue;
                    }
                    if ("KEEP".equals(errorMode)) {
                        outputs.add("ERROR: " + e.getMessage());
                        continue;
                    }
                    return failNode(ctx, "LOOP", name, "循环执行异常：" + e.getMessage());
                }
                if (shouldBreak(config, ctx.input, vars)) {
                    break;
                }
            }
        } else {
            outputs.addAll(items);
        }
        String json = AiJson.toJson(outputs);
        vars.put(outputAlias, json);
        vars.put("items", json);
        vars.put("item_count", outputs.size());
        putAlias(config, vars, json);
        return doneNode(ctx, "LOOP", name, current, vars, state, json, "共 " + outputs.size() + " 项", t0);
    }

    private record LoopSpec(long t0, boolean whileMode, int max, List<Object> items, String itemAlias,
                            String indexAlias, String outputAlias, String bodyOutput, String errorMode,
                            String bodyEntry, String bodyExit) {
    }

    private record LoopOutcome(int index, ExecResult result, Object value) {
    }

    private ExecResult runInlineLoop(RunCtx ctx, AiWorkflowGraph graph, JsonNode config, String name, String current,
                                     Map<String, Object> vars, NodeState state, LoopSpec spec) {
        if (spec.bodyEntry().isBlank() || spec.bodyExit().isBlank()) {
            return failNode(ctx, "LOOP", name, "内联循环体必须同时配置入口节点和出口节点");
        }
        Set<String> allowed = new HashSet<>();
        JsonNode ids = config.path("loopBodyNodeIds");
        if (!ids.isArray() || ids.isEmpty()) {
            ids = config.path("bodyNodeIds");
        }
        for (JsonNode id : ids) {
            if (!id.asText("").isBlank()) {
                allowed.add(id.asText(""));
            }
        }
        if (allowed.isEmpty()) {
            return failNode(ctx, "LOOP", name, "内联循环体节点范围不能为空");
        }
        allowed.add(spec.bodyEntry());
        allowed.add(spec.bodyExit());
        for (String bodyId : allowed) {
            JsonNode bn = graph.node(bodyId);
            if (bn == null) {
                return failNode(ctx, "LOOP", name, "循环体节点不存在：" + bodyId);
            }
            String bt = bn.path("type").asText("").toUpperCase();
            if (List.of("LOOP", "PARALLEL", "INTERACTION", "APPROVAL", "USER_INPUT", "PAGE_ACTION").contains(bt)) {
                return failNode(ctx, "LOOP", name, "循环体内不支持节点类型：" + bt + "（" + bodyId + "）");
            }
        }
        int parallelism = Math.max(1, Math.min(8,
                config.path("loopParallelism").asInt(config.path("parallelism").asInt(1))));
        boolean hasBreak = !AiWorkflowOps.jsonNode(config, "breakConditions").isEmpty();
        boolean serial = spec.whileMode() || spec.max <= 1 || parallelism <= 1 || hasBreak;
        int total = spec.whileMode() ? spec.max() : spec.items().size();
        List<Object> outputs = new ArrayList<>();
        List<LoopOutcome> outcomes = new ArrayList<>();
        if (serial) {
            Object lastItem = null;
            for (int i = 0; i < total; i++) {
                if (i > 0 && shouldBreak(config, ctx.input, vars)) {
                    break;
                }
                Object item = spec.whileMode()
                        ? (lastItem == null ? AiWorkflowOps.raw(text(config, "loopItems", "{{last}}"), ctx.input, vars)
                        : lastItem)
                        : spec.items().get(i);
                Map<String, Object> iterVars = new LinkedHashMap<>(vars);
                bindLoopItem(iterVars, spec, item, i);
                LoopOutcome outcome = executeLoopIteration(ctx, graph, allowed, spec, iterVars, i);
                if (outcome.result() != null && !"SUCCESS".equals(outcome.result().status())) {
                    ExecResult failed = handleLoopFailure(ctx, name, spec, outputs, i, outcome);
                    if (failed != null) {
                        return failed;
                    }
                    continue;
                }
                mergeLoopVars(vars, iterVars, spec);
                Object val = loopIterationValue(outcome.result(), spec.bodyOutput(), ctx.input, iterVars, allowed,
                        spec.bodyExit());
                outputs.add(val);
                lastItem = val;
                if (spec.whileMode() && shouldBreak(config, ctx.input, vars)) {
                    break;
                }
            }
        } else {
            Semaphore gate = new Semaphore(parallelism);
            List<Future<LoopOutcome>> futures = new ArrayList<>();
            List<Map<String, Object>> branchVars = new ArrayList<>();
            for (int i = 0; i < total; i++) {
                Object item = spec.items().get(i);
                Map<String, Object> iterVars = new LinkedHashMap<>(vars);
                bindLoopItem(iterVars, spec, item, i);
                branchVars.add(iterVars);
                final int index = i;
                futures.add(FORK_EXECUTOR.submit(() -> {
                    gate.acquire();
                    try {
                        return executeLoopIteration(ctx, graph, allowed, spec, iterVars, index);
                    } finally {
                        gate.release();
                    }
                }));
            }
            for (Future<LoopOutcome> future : futures) {
                try {
                    outcomes.add(future.get());
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                    return failNode(ctx, "LOOP", name, "循环并行执行异常：" + e.getMessage());
                }
            }
            outcomes.sort((a, b) -> Integer.compare(a.index(), b.index()));
            for (LoopOutcome outcome : outcomes) {
                if (outcome.result() != null && !"SUCCESS".equals(outcome.result().status())) {
                    ExecResult failed = handleLoopFailure(ctx, name, spec, outputs, outcome.index(), outcome);
                    if (failed != null) {
                        return failed;
                    }
                    continue;
                }
                Map<String, Object> iterVars = branchVars.get(outcome.index());
                outcomesMerge(vars, iterVars, spec);
                outputs.add(loopIterationValue(outcome.result(), spec.bodyOutput(), ctx.input, iterVars, allowed,
                        spec.bodyExit()));
            }
        }
        String json = AiJson.toJson(outputs);
        vars.put(spec.outputAlias(), json);
        vars.put("items", json);
        vars.put("item_count", outputs.size());
        putAlias(config, vars, json);
        return doneNode(ctx, "LOOP", name, current, vars, state, json, "共 " + outputs.size() + " 项", spec.t0());
    }

    private static void bindLoopItem(Map<String, Object> iterVars, LoopSpec spec, Object item, int index) {
        iterVars.put("item", item);
        iterVars.put("index", index);
        iterVars.put(spec.itemAlias(), item);
        iterVars.put(spec.indexAlias(), index);
    }

    private LoopOutcome executeLoopIteration(RunCtx ctx, AiWorkflowGraph graph, Set<String> allowed, LoopSpec spec,
                                             Map<String, Object> iterVars, int index) {
        RunCtx child = new RunCtx(ctx.tenantId, ctx.cctx.userId(), ctx.cctx.deptId(), ctx.cctx.admin(), ctx.ip,
                ctx.workflowId, ctx.graphJson, ctx.defaultModelId, ctx.input, ctx.cctx.runId(),
                ctx.cctx.conversationId(), ctx.cctx.messageId(), ctx.agentId,
                scopedKey(ctx, "iter:" + spec.bodyEntry() + ":" + index));
        child.seq = ctx.seq;
        child.depth = ctx.depth + 1;
        child.mocks.putAll(ctx.mocks);
        child.bind(chatRepo);
        ExecResult r = execFlow(child, graph, spec.bodyEntry(), iterVars, null, 0,
                new FlowScope(allowed, spec.bodyExit()));
        ctx.addTokens((int) child.promptTokens.get(), (int) child.completionTokens.get());
        return new LoopOutcome(index, r, null);
    }

    private ExecResult handleLoopFailure(RunCtx ctx, String name, LoopSpec spec, List<Object> outputs, int index,
                                         LoopOutcome outcome) {
        String err = "循环第 " + (index + 1) + " 项执行失败："
                + (outcome.result() == null ? "未知错误" : (outcome.result().error() == null
                ? outcome.result().status() : outcome.result().error()));
        if ("SKIP".equals(spec.errorMode())) {
            outputs.add("");
            return null;
        }
        if ("KEEP".equals(spec.errorMode())) {
            outputs.add("ERROR: " + err);
            return null;
        }
        return failNode(ctx, "LOOP", name, err);
    }

    private static Object loopIterationValue(ExecResult result, String bodyOutput, String input,
                                             Map<String, Object> iterVars, Set<String> allowed, String bodyExit) {
        if (!bodyOutput.isBlank()) {
            String v = AiWorkflowOps.value(bodyOutput, input, iterVars);
            if (!v.isBlank()) {
                return v;
            }
        }
        String val = result == null ? "" : (result.answer() == null || result.answer().isBlank()
                ? result.last() : result.answer());
        return val == null ? "" : val;
    }

    private static void mergeLoopVars(Map<String, Object> vars, Map<String, Object> iterVars, LoopSpec spec) {
        for (Map.Entry<String, Object> entry : iterVars.entrySet()) {
            String key = entry.getKey();
            if ("input".equals(key) || "item".equals(key) || "index".equals(key)
                    || spec.itemAlias().equals(key) || spec.indexAlias().equals(key)) {
                continue;
            }
            vars.put(key, entry.getValue());
        }
    }

    private static void outcomesMerge(Map<String, Object> vars, Map<String, Object> iterVars, LoopSpec spec) {
        mergeLoopVars(vars, iterVars, spec);
    }

    private static boolean shouldBreak(JsonNode config, String input, Map<String, Object> vars) {
        JsonNode conds = AiWorkflowOps.jsonNode(config, "breakConditions");
        if (!conds.isArray() || conds.isEmpty()) {
            return false;
        }
        boolean any = "OR".equalsIgnoreCase(text(config, "breakLogic", "AND"));
        boolean allTrue = true;
        boolean hasAnyTrue = false;
        for (JsonNode cond : conds) {
            if (!cond.isObject()) {
                continue;
            }
            boolean ok = evalBreakCondition(cond, input, vars);
            allTrue = allTrue && ok;
            hasAnyTrue = hasAnyTrue || ok;
        }
        return any ? hasAnyTrue : allTrue;
    }

    private static boolean evalBreakCondition(JsonNode cond, String input, Map<String, Object> vars) {
        String left = AiWorkflowOps.operand(text(cond, "left", ""), input, vars, true);
        String op = text(cond, "op", "eq").toLowerCase();
        String right = AiWorkflowOps.operand(text(cond, "right", ""), input, vars, false);
        return switch (op) {
            case "eq", "==" -> left.equals(right);
            case "ne", "!=" -> !left.equals(right);
            case "contains" -> left.contains(right);
            case "not_contains" -> !left.contains(right);
            case "gt", ">" -> compareValues(left, right) > 0;
            case "lt", "<" -> compareValues(left, right) < 0;
            case "gte", ">=" -> compareValues(left, right) >= 0;
            case "lte", "<=" -> compareValues(left, right) <= 0;
            case "empty" -> left.isBlank();
            case "not_empty" -> !left.isBlank();
            case "regex" -> {
                try {
                    yield java.util.regex.Pattern.compile(right).matcher(left).find();
                } catch (Exception e) {
                    yield false;
                }
            }
            default -> false;
        };
    }

    private ExecResult runAggregate(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                                    NodeState state) {
        long t0 = System.currentTimeMillis();
        String mode = text(config, "aggregateMode", "list").toLowerCase();
        List<Object> values = new ArrayList<>();
        Map<String, Object> objectValues = new LinkedHashMap<>();
        JsonNode items = AiWorkflowOps.jsonNode(config, "aggregateItems");
        if (items.isArray() && !items.isEmpty()) {
            for (JsonNode item : items) {
                if (!item.isObject()) {
                    continue;
                }
                String itemName = text(item, "name", "");
                Object val = AiWorkflowOps.raw(text(item, "source", ""), ctx.input, vars);
                values.add(val);
                if (!itemName.isBlank()) {
                    objectValues.put(itemName, val);
                }
            }
        } else {
            for (String line : text(config, "aggregateValues", "{{last}}").split("\\n")) {
                if (!line.isBlank()) {
                    values.add(AiWorkflowOps.raw(line.trim(), ctx.input, vars));
                }
            }
        }
        String result;
        switch (mode) {
            case "object" -> result = AiJson.toJson(objectValues.isEmpty() ? values : objectValues);
            case "array" -> result = AiJson.toJson(values);
            case "text" -> {
                String template = text(config, "aggregateTemplate", "");
                if (!template.isBlank()) {
                    result = AiRules.renderTemplate(template, ctx.input, vars);
                } else {
                    result = values.isEmpty() ? "" : String.valueOf(values.get(0));
                }
            }
            case "first_non_empty" -> {
                String picked = "";
                for (Object v : values) {
                    String s = v instanceof String str ? str : AiJson.toJson(v);
                    if (s != null && !s.isBlank()) {
                        picked = s;
                        break;
                    }
                }
                result = picked;
            }
            case "join" -> {
                String sep = text(config, "aggregateSeparator", "");
                if (sep.isEmpty()) {
                    sep = "\n";
                }
                List<String> parts = new ArrayList<>();
                for (Object v : values) {
                    parts.add(v instanceof String s ? s : AiJson.toJson(v));
                }
                result = String.join(sep, parts);
            }
            case "sum" -> {
                double sum = 0;
                for (Object v : values) {
                    sum += toNumber(v);
                }
                result = sum == Math.rint(sum) ? String.valueOf((long) sum) : String.valueOf(sum);
            }
            case "first" -> {
                Object v = values.isEmpty() ? "" : values.get(0);
                result = v instanceof String s ? s : AiJson.toJson(v);
            }
            case "last" -> {
                Object v = values.isEmpty() ? "" : values.get(values.size() - 1);
                result = v instanceof String s ? s : AiJson.toJson(v);
            }
            default -> result = AiJson.toJson(values);
        }
        String alias = firstNonEmpty(text(config, "aggregateName", ""), "var");
        vars.put(alias, result);
        putAlias(config, vars, result);
        return doneNode(ctx, "VARIABLE_AGGREGATE", name, current, vars, state, result, alias + "=" + mode, t0);
    }

    private ExecResult runListProcess(RunCtx ctx, JsonNode config, String name, String current,
                                      Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        List<Object> list = new ArrayList<>(AiWorkflowOps.asList(
                AiWorkflowOps.raw(firstNonEmpty(text(config, "listExpr", ""), text(config, "source", ""),
                        "{{last}}"), ctx.input, vars)));
        JsonNode ops = AiWorkflowOps.jsonNode(config, "listOperations");
        if (ops.isArray() && !ops.isEmpty()) {
            for (JsonNode op : ops) {
                if (!op.isObject()) {
                    continue;
                }
                applyListOperation(list, op, ctx.input, vars);
            }
        } else {
            applyLegacyListProcess(list, config, ctx.input, vars);
        }
        String json = AiJson.toJson(list);
        putAlias(config, vars, json);
        return doneNode(ctx, "LIST_PROCESS", name, current, vars, state, json, "count=" + list.size(), t0);
    }

    private static void applyLegacyListProcess(List<Object> list, JsonNode config, String input,
                                               Map<String, Object> vars) {
        String filter = AiRules.renderTemplate(text(config, "listFilter", ""), input, vars).trim();
        String select = text(config, "listSelect", "").trim();
        if (!filter.isBlank()) {
            String needle = filter.toLowerCase();
            list.removeIf(item -> !AiWorkflowOps.field(item, select).toLowerCase().contains(needle)
                    && !String.valueOf(item).toLowerCase().contains(needle));
        }
        String sort = text(config, "listSort", "").trim();
        if (!sort.isBlank()) {
            boolean desc = sort.startsWith("-");
            String field = desc || sort.startsWith("+") ? sort.substring(1) : sort;
            list.sort((a, b) -> {
                int cmp = compareValues(AiWorkflowOps.field(a, field), AiWorkflowOps.field(b, field));
                return desc ? -cmp : cmp;
            });
        }
        int limit = config.path("listLimit").asInt(0);
        if (limit > 0 && list.size() > limit) {
            list.removeAll(list.subList(Math.min(limit, 200), list.size()));
        }
        if (!select.isBlank()) {
            List<Object> mapped = new ArrayList<>();
            for (Object item : list) {
                mapped.add(AiWorkflowOps.field(item, select));
            }
            list.clear();
            list.addAll(mapped);
        }
    }

    private static void applyListOperation(List<Object> list, JsonNode op, String input, Map<String, Object> vars) {
        String type = text(op, "type", "").toLowerCase();
        String field = text(op, "field", "");
        switch (type) {
            case "filter" -> {
                JsonNode conditions = op.path("conditions");
                if (conditions.isArray() && !conditions.isEmpty()) {
                    boolean all = !"OR".equalsIgnoreCase(text(op, "logic", "AND"));
                    list.removeIf(item -> {
                        boolean matched = all;
                        for (JsonNode cond : conditions) {
                            if (!cond.isObject()) {
                                continue;
                            }
                            String condField = firstNonEmpty(text(cond, "field", ""), text(cond, "left", ""));
                            if (condField.startsWith("item.")) {
                                condField = condField.substring(5);
                            }
                            String actual = AiWorkflowOps.field(item, condField);
                            String expect = renderValue(firstNonEmpty(text(cond, "value", ""),
                                    text(cond, "right", "")), input, vars);
                            String cmp = firstNonEmpty(text(cond, "operator", ""), text(cond, "op", ""), "eq")
                                    .toLowerCase();
                            boolean ok = matchListFilter(actual, cmp, expect);
                            matched = all ? matched && ok : matched || ok;
                        }
                        return !matched;
                    });
                } else {
                    String expect = renderValue(text(op, "value", ""), input, vars);
                    String cmp = firstNonEmpty(text(op, "operator", ""), text(op, "op", ""), "eq").toLowerCase();
                    list.removeIf(item -> {
                        String actual = AiWorkflowOps.field(item, field);
                        return !matchListFilter(actual, cmp, expect);
                    });
                }
            }
            case "sort" -> {
                boolean desc = "desc".equalsIgnoreCase(text(op, "order", "asc"));
                list.sort((a, b) -> {
                    int cmp = compareValues(AiWorkflowOps.field(a, field), AiWorkflowOps.field(b, field));
                    return desc ? -cmp : cmp;
                });
            }
            case "unique", "dedupe", "distinct", "remove_duplicates" -> {
                java.util.Set<String> seen = new java.util.HashSet<>();
                list.removeIf(item -> !seen.add(field.isBlank() ? String.valueOf(item) : AiWorkflowOps.field(item, field)));
            }
            case "limit" -> {
                int count = op.path("count").asInt(0);
                if (count > 0 && list.size() > count) {
                    list.removeAll(list.subList(Math.min(count, 200), list.size()));
                }
            }
            case "offset" -> {
                int count = Math.max(0, op.path("count").asInt(0));
                if (count > 0 && list.size() > count) {
                    list.subList(0, Math.min(count, list.size())).clear();
                }
            }
            case "select", "pluck" -> {
                JsonNode fields = op.path("fields");
                List<Object> mapped = new ArrayList<>();
                if (fields.isArray() && !fields.isEmpty()) {
                    for (Object item : list) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (JsonNode f : fields) {
                            String fname = f.asText("");
                            row.put(fname, AiWorkflowOps.field(item, fname));
                        }
                        mapped.add(row);
                    }
                } else {
                    for (Object item : list) {
                        mapped.add(AiWorkflowOps.field(item, field));
                    }
                }
                list.clear();
                list.addAll(mapped);
            }
            case "reverse" -> java.util.Collections.reverse(list);
            case "flatten" -> {
                List<Object> flat = new ArrayList<>();
                for (Object item : list) {
                    List<Object> sub = AiWorkflowOps.asList(item);
                    flat.addAll(sub.isEmpty() ? List.of(item) : sub);
                }
                list.clear();
                list.addAll(flat);
            }
            default -> {
                // 未知操作类型忽略，保持兼容
            }
        }
    }

    private static boolean matchListFilter(String actual, String cmp, String expect) {
        return switch (cmp) {
            case "eq", "==", "equals" -> actual.equals(expect);
            case "ne", "!=", "not_equals" -> !actual.equals(expect);
            case "contains" -> actual.contains(expect);
            case "not_contains" -> !actual.contains(expect);
            case "starts_with" -> actual.startsWith(expect);
            case "ends_with" -> actual.endsWith(expect);
            case "in" -> {
                boolean found = false;
                for (String part : expect.split("[,，]")) {
                    if (actual.equals(part.trim())) {
                        found = true;
                        break;
                    }
                }
                yield found;
            }
            case "not_in" -> {
                boolean found = true;
                for (String part : expect.split("[,，]")) {
                    if (actual.equals(part.trim())) {
                        found = false;
                        break;
                    }
                }
                yield found;
            }
            case "gt", ">" -> compareValues(actual, expect) > 0;
            case "lt", "<" -> compareValues(actual, expect) < 0;
            case "gte", ">=" -> compareValues(actual, expect) >= 0;
            case "lte", "<=" -> compareValues(actual, expect) <= 0;
            case "empty" -> actual.isBlank();
            case "not_empty" -> !actual.isBlank();
            case "regex" -> {
                try {
                    yield java.util.regex.Pattern.compile(expect).matcher(actual).find();
                } catch (Exception e) {
                    yield false;
                }
            }
            default -> actual.contains(expect);
        };
    }

    private ExecResult runCode(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                               NodeState state) {
        long t0 = System.currentTimeMillis();
        String code = text(config, "code", "").trim();
        if (code.isBlank()) {
            return failNode(ctx, "CODE", name, "代码节点必须填写代码");
        }
        String out;
        try {
            Map<String, Object> evalVars = new LinkedHashMap<>(vars);
            JsonNode inputs = AiWorkflowOps.jsonNode(config, "codeInputs");
            if (inputs.isObject()) {
                inputs.properties().forEach(e -> evalVars.put(e.getKey(), renderArg(e.getValue(), ctx.input, vars)));
            }
            out = evalCode(code, ctx.input, evalVars);
            JsonNode outNode = AiWorkflowOps.firstJson(out);
            if (outNode != null && outNode.isObject()) {
                outNode.properties().forEach(e -> vars.putIfAbsent(e.getKey(), AiWorkflowOps.toJava(e.getValue())));
            }
        } catch (Exception e) {
            return failNode(ctx, "CODE", name, "代码执行失败：" + e.getMessage());
        }
        putAlias(config, vars, out);
        return doneNode(ctx, "CODE", name, current, vars, state, out, code, t0);
    }

    private ExecResult runFileInput(RunCtx ctx, JsonNode config, String name, String current,
                                    Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String expr = text(config, "fileInputExpr", text(config, "sourceExpr", "{{input}}"));
        String src = AiWorkflowOps.value(expr, ctx.input, vars);
        String text;
        try {
            text = AiWorkflowOps.decodeDataUri(src);
        } catch (Exception e) {
            return failNode(ctx, "FILE_INPUT", name, e.getMessage());
        }
        putAlias(config, vars, text);
        String fileName = text(config, "fileInputFileName", "");
        if (!fileName.isBlank()) {
            vars.put("fileName", AiRules.renderTemplate(fileName, ctx.input, vars));
        }
        return doneNode(ctx, "FILE_INPUT", name, current, vars, state, text, "chars=" + text.length(), t0);
    }

    private ExecResult runFileOutput(RunCtx ctx, JsonNode config, String name, String current,
                                     Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String content = AiWorkflowOps.value(text(config, "fileOutputContent", "{{last}}"), ctx.input, vars);
        String fileName = AiRules.renderTemplate(text(config, "fileOutputName", "output.txt"), ctx.input, vars).trim();
        String format = text(config, "fileOutputFormat", "txt").toLowerCase();
        try {
            Map<String, Object> out = new LinkedHashMap<>();
            byte[] binary = null;
            String mime;
            switch (format) {
                case "json" -> mime = "application/json";
                case "csv" -> {
                    mime = "text/csv";
                    if (content.trim().startsWith("[")) {
                        content = toCsv(content);
                    }
                }
                case "md" -> mime = "text/markdown";
                case "xlsx" -> {
                    mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
                    binary = buildXlsx(content);
                }
                case "docx" -> {
                    mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
                    binary = buildDocx(content);
                }
                default -> mime = "text/plain";
            }
            if (fileName.isBlank()) {
                fileName = "output." + format;
            }
            byte[] rawBytes = binary != null ? binary : content.getBytes(StandardCharsets.UTF_8);
            String dataUri = binary != null
                    ? "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(binary)
                    : AiWorkflowOps.dataUri(mime, content);
            out.put("fileName", fileName);
            out.put("mimeType", mime);
            out.put("size", rawBytes.length);
            out.put("dataUri", dataUri);
            String json = AiJson.toJson(out);
            putAlias(config, vars, json);
            return doneNode(ctx, "FILE_OUTPUT", name, current, vars, state, json, fileName, t0);
        } catch (Exception e) {
            return failNode(ctx, "FILE_OUTPUT", name, "文件生成失败：" + e.getMessage());
        }
    }

    private static byte[] buildXlsx(String content) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            JsonNode arr = AiWorkflowOps.firstJson(content);
            int rowIndex = 0;
            if (arr != null && arr.isArray()) {
                if (!arr.isEmpty() && arr.get(0).isObject()) {
                    List<String> columns = new ArrayList<>();
                    arr.get(0).properties().forEach(e -> columns.add(e.getKey()));
                    Row header = sheet.createRow(rowIndex++);
                    for (int c = 0; c < columns.size(); c++) {
                        header.createCell(c).setCellValue(columns.get(c));
                    }
                    for (JsonNode item : arr) {
                        Row row = sheet.createRow(rowIndex++);
                        for (int c = 0; c < columns.size(); c++) {
                            setCell(row, c, item.path(columns.get(c)));
                        }
                    }
                } else {
                    for (JsonNode item : arr) {
                        setCell(sheet.createRow(rowIndex++), 0, item);
                    }
                }
            } else {
                for (String line : content.split("\\n")) {
                    Row row = sheet.createRow(rowIndex++);
                    String[] cells = line.split(",", -1);
                    for (int c = 0; c < cells.length; c++) {
                        row.createCell(c).setCellValue(cells[c]);
                    }
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static void setCell(Row row, int column, JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            row.createCell(column).setBlank();
            return;
        }
        if (value.isNumber()) {
            row.createCell(column).setCellValue(value.asDouble());
        } else if (value.isBoolean()) {
            row.createCell(column).setCellValue(value.asBoolean());
        } else {
            row.createCell(column).setCellValue(value.isTextual() ? value.asText() : value.toString());
        }
    }

    private static byte[] buildDocx(String content) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String line : content.split("\\r?\\n", -1)) {
                XWPFParagraph paragraph = doc.createParagraph();
                paragraph.createRun().setText(line);
            }
            doc.write(out);
            return out.toByteArray();
        }
    }

    private ExecResult runExtract(RunCtx ctx, JsonNode config, String name, String current, Map<String, Object> vars,
                                  NodeState state, String type) {
        long t0 = System.currentTimeMillis();
        String srcExpr = text(config, "sourceExpr", "{{input}}");
        String src = AiWorkflowOps.value(srcExpr, ctx.input, vars);
        int maxChars = config.path("extractMaxChars").asInt(20000);
        if (maxChars > 0 && src.length() > maxChars) {
            src = src.substring(0, maxChars);
        }
        JsonNode schema = AiWorkflowOps.jsonNode(config, "extractFields");
        if ("PARAM_EXTRACT".equals(type) && "llm".equalsIgnoreCase(text(config, "paramMode", "expression"))) {
            String out;
            try {
                String system = text(config, "paramSystemPrompt", "");
                if (system.isBlank()) {
                    system = "你是参数抽取器。根据给定字段定义从输入中抽取参数，只输出合法 JSON 对象，不要解释。";
                }
                String schemaText = schema.isArray() ? schema.toString() : text(config, "fieldsText", "");
                String userPrompt = renderValue(text(config, "paramUserPrompt", "{{input}}"), ctx.input, vars);
                String prompt = "字段定义：" + schemaText + "\n输入：" + userPrompt;
                JsonNode params = AiWorkflowOps.jsonNode(config, "modelParams");
                int maxTokens = params.path("maxTokens").asInt(config.path("maxTokens").asInt(1024));
                double temp = params.path("temperature").asDouble(config.path("temperature").asDouble(0.1));
                out = callLlm(ctx, config, system, prompt, maxTokens, temp);
                JsonNode parsed = AiWorkflowOps.firstJson(out);
                if (parsed != null && parsed.isObject()) {
                    out = parsed.toString();
                }
            } catch (Exception e) {
                return failNode(ctx, type, name, "参数抽取失败：" + e.getMessage());
            }
            putAlias(config, vars, out);
            return doneNode(ctx, type, name, current, vars, state, out, "llm", t0);
        }
        String format = text(config, "extractFormat", "text").toLowerCase();
        if ("markdown".equals(format)) {
            src = src.replaceAll("(?m)^#{1,6}\\s*", "").replace("**", "").replace("`", "");
        }
        String mode = text(config, "extractMode", "auto");
        String fields = text(config, "fieldsText", text(config, "docExtractFields", ""));
        Map<String, Object> out = AiWorkflowOps.extract(src, mode, fields);
        if (schema.isArray()) {
            for (JsonNode field : schema) {
                String fname = text(field, "name", "");
                if (fname.isBlank()) {
                    continue;
                }
                Object actual = out.get(fname);
                if (actual == null || String.valueOf(actual).isBlank()) {
                    String source = firstNonEmpty(text(field, "source", ""), text(field, "path", ""), fname);
                    String candidate = AiWorkflowOps.field(src, source);
                    if (!candidate.isBlank()) {
                        out.put(fname, candidate);
                        actual = candidate;
                    }
                }
                if (field.path("required").asBoolean(false) && (actual == null || String.valueOf(actual).isBlank())) {
                    return failNode(ctx, type, name, "缺少必填抽取字段：" + fname);
                }
            }
        }
        String json = AiJson.toJson(out);
        putAlias(config, vars, json);
        return doneNode(ctx, type, name, current, vars, state, json, "fields=" + out.size(), t0);
    }

    private ExecResult runTemplate(RunCtx ctx, JsonNode config, String name, String current,
                                   Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String tpl = text(config, "template", "{{last}}");
        String out = AiRules.renderTemplate(tpl, ctx.input, vars);
        putAlias(config, vars, out);
        return doneNode(ctx, "TEMPLATE_TRANSFORM", name, current, vars, state, out, tpl, t0);
    }

    private static Map<String, Object> parseFields(String fieldsText, String input, Map<String, Object> vars) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (fieldsText == null || fieldsText.isBlank()) {
            return out;
        }
        for (String line : fieldsText.split("\\n")) {
            int idx = line.indexOf('=');
            if (idx <= 0) {
                idx = line.indexOf(':');
            }
            if (idx <= 0) {
                continue;
            }
            String key = line.substring(0, idx).trim();
            String val = line.substring(idx + 1).trim();
            if (!key.isEmpty()) {
                out.put(key, val.contains("{{") ? AiRules.renderTemplate(val, input, vars) : val);
            }
        }
        return out;
    }

    private static Map<String, Object> inputParams(String input, Map<String, Object> vars) {
        Map<String, Object> out = new LinkedHashMap<>();
        Object p = vars.get("params");
        if (p instanceof Map<?, ?> m) {
            m.forEach((k, v) -> out.put(String.valueOf(k), v));
        } else if (p instanceof String s && s.trim().startsWith("{")) {
            try {
                JsonNode n = MAPPER.readTree(s);
                n.properties().forEach(e -> out.put(e.getKey(), AiWorkflowOps.toJava(e.getValue())));
            } catch (Exception ignore) {
                // 忽略非法 params
            }
        }
        if (input != null && input.trim().startsWith("{")) {
            try {
                JsonNode n = MAPPER.readTree(input);
                if (n.isObject()) {
                    n.properties().forEach(e -> out.putIfAbsent(e.getKey(), AiWorkflowOps.toJava(e.getValue())));
                }
            } catch (Exception ignore) {
                // 普通文本输入
            }
        }
        return out;
    }

    private static Object parseJsonOrText(String s) {
        String t = s == null ? "" : s.trim();
        if (t.startsWith("{") || t.startsWith("[")) {
            try {
                return AiWorkflowOps.toJava(MAPPER.readTree(t));
            } catch (Exception ignore) {
                return s;
            }
        }
        return s;
    }

    private static Map<String, String> parseHeaders(String raw, String input, Map<String, Object> vars) {
        Map<String, String> headers = new LinkedHashMap<>();
        String text = AiRules.renderTemplate(raw == null ? "" : raw, input, vars).trim();
        if (text.isEmpty()) {
            return headers;
        }
        if (text.startsWith("{")) {
            try {
                MAPPER.readTree(text).properties().forEach(e -> headers.put(e.getKey(), e.getValue().asText("")));
                return headers;
            } catch (Exception ignore) {
                // 按行解析
            }
        }
        for (String line : text.split("\\n")) {
            int idx = line.indexOf(':');
            if (idx > 0) {
                headers.put(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
            }
        }
        return headers;
    }

    private static Object renderToolArgs(JsonNode args, String input, Map<String, Object> vars) {
        if (args == null || args.isMissingNode() || args.isNull()) {
            return new LinkedHashMap<>();
        }
        if (args.isTextual()) {
            String s = AiRules.renderTemplate(args.asText(), input, vars).trim();
            if (s.isEmpty()) {
                return new LinkedHashMap<>();
            }
            Object parsed = parseJsonOrText(s);
            return parsed instanceof Map<?, ?> ? parsed : Map.of("input", s);
        }
        return renderArg(args, input, vars);
    }

    private static String mcpText(JsonNode result) {
        JsonNode content = result.path("content");
        if (content.isArray() && !content.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode item : content) {
                if (item.has("text")) {
                    sb.append(item.path("text").asText(""));
                } else {
                    sb.append(item.toString());
                }
            }
            if (!sb.isEmpty()) {
                return sb.toString();
            }
        }
        return result.isTextual() ? result.asText() : result.toString();
    }

    private static String stripSse(String body) {
        String b = body == null ? "" : body.trim();
        if (!b.startsWith("data:") && !b.startsWith("event:")) {
            return b.isEmpty() ? "{}" : b;
        }
        String last = "";
        for (String line : b.split("\\n")) {
            String l = line.trim();
            if (l.startsWith("data:")) {
                String d = l.substring(5).trim();
                if (!d.isEmpty() && !"[DONE]".equals(d)) {
                    last = d;
                }
            }
        }
        return last.isEmpty() ? "{}" : last;
    }

    private static String evalCode(String code, String input, Map<String, Object> vars) {
        String c = code.trim();
        if (c.startsWith("return")) {
            c = c.substring(6).trim();
        }
        while (c.endsWith(";")) {
            c = c.substring(0, c.length() - 1).trim();
        }
        if (c.contains("{{") && !c.matches("(?s).*[\"']\\s*\\+\\s*\\{\\{.*")) {
            return AiRules.renderTemplate(c, input, vars);
        }
        Object v = evalCodeExpr(c, input, vars);
        return v instanceof String s ? s : AiJson.toJson(v);
    }

    private static Object evalCodeExpr(String expr, String input, Map<String, Object> vars) {
        List<String> plus = splitTop(expr, '+');
        if (plus.size() > 1) {
            List<Object> vals = new ArrayList<>();
            boolean text = false;
            for (String part : plus) {
                Object v = evalCodeExpr(part.trim(), input, vars);
                vals.add(v);
                text = text || v instanceof String;
            }
            if (text) {
                StringBuilder sb = new StringBuilder();
                for (Object v : vals) {
                    sb.append(v instanceof String s ? s : (v instanceof Double d && d == Math.rint(d)
                            ? String.valueOf(d.longValue()) : String.valueOf(v)));
                }
                return sb.toString();
            }
            double sum = 0;
            for (Object v : vals) {
                sum += toNumber(v);
            }
            return sum == Math.rint(sum) ? (Object) (long) sum : (Object) sum;
        }
        String s = expr.trim();
        if ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\""))) {
            return s.substring(1, s.length() - 1).replace("\\n", "\n");
        }
        if (s.contains("{{")) {
            return AiRules.renderTemplate(s, input, vars);
        }
        if (s.matches("-?\\d+(\\.\\d+)?")) {
            return s.contains(".") ? Double.parseDouble(s) : Long.parseLong(s);
        }
        if ("true".equals(s) || "false".equals(s)) {
            return Boolean.parseBoolean(s);
        }
        if (s.startsWith("{") || s.startsWith("[")) {
            return parseJsonOrText(s);
        }
        return AiWorkflowOps.value(s, input, vars);
    }

    private static List<String> splitTop(String expr, char op) {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int depth = 0;
        char quote = 0;
        for (int i = 0; i < expr.length(); i++) {
            char ch = expr.charAt(i);
            if (quote != 0) {
                if (ch == quote) {
                    quote = 0;
                }
                cur.append(ch);
                continue;
            }
            if (ch == '\'' || ch == '"') {
                quote = ch;
            } else if (ch == '(' || ch == '[' || ch == '{') {
                depth++;
            } else if (ch == ')' || ch == ']' || ch == '}') {
                depth--;
            }
            if (ch == op && depth == 0) {
                parts.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        parts.add(cur.toString());
        return parts;
    }

    private static String toCsv(String json) {
        try {
            JsonNode arr = MAPPER.readTree(json);
            if (!arr.isArray() || arr.isEmpty()) {
                return json;
            }
            List<String> cols = new ArrayList<>();
            if (arr.get(0).isObject()) {
                arr.get(0).properties().forEach(e -> cols.add(e.getKey()));
            }
            StringBuilder sb = new StringBuilder();
            if (cols.isEmpty()) {
                for (JsonNode row : arr) {
                    sb.append(csvCell(row.asText(""))).append('\n');
                }
                return sb.toString();
            }
            for (int i = 0; i < cols.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(csvCell(cols.get(i)));
            }
            sb.append('\n');
            for (JsonNode row : arr) {
                for (int i = 0; i < cols.size(); i++) {
                    if (i > 0) {
                        sb.append(',');
                    }
                    JsonNode cell = row.path(cols.get(i));
                    sb.append(csvCell(cell.isTextual() ? cell.asText() : cell.toString()));
                }
                sb.append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return json;
        }
    }

    private static String csvCell(String s) {
        String v = s == null ? "" : s;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static double toNumber(Object v) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        if (v != null && String.valueOf(v).trim().matches("-?\\d+(\\.\\d+)?")) {
            return Double.parseDouble(String.valueOf(v).trim());
        }
        return 0;
    }

    private static int compareValues(Object a, Object b) {
        String sa = a == null ? "" : String.valueOf(a);
        String sb = b == null ? "" : String.valueOf(b);
        if (sa.matches("-?\\d+(\\.\\d+)?") && sb.matches("-?\\d+(\\.\\d+)?")) {
            return Double.compare(Double.parseDouble(sa), Double.parseDouble(sb));
        }
        return sa.compareTo(sb);
    }

    private ExecResult runTool(RunCtx ctx, JsonNode config, String current, List<AiWorkflowGraph.Edge> out,
                               Map<String, Object> vars, NodeState state, String stopAt) {
        long t0 = System.currentTimeMillis();
        String code = text(config, "code", "");
        Map<String, Object> args = new LinkedHashMap<>();
        JsonNode argsNode = config.path("args");
        if (argsNode.isObject()) {
            for (Map.Entry<String, JsonNode> e : argsNode.properties()) {
                args.put(e.getKey(), renderArg(e.getValue(), ctx.input, vars));
            }
        }
        AiCapabilityExecutor.ToolMeta tool = executor.findTool(ctx.tenantId, code);
        if (tool == null || !tool.enabled()) {
            state.last = "工具不可用：" + code;
            vars.put(current, state.last);
            ctx.step("TOOL", code, "FAILED", AiJson.toJson(args), state.last, 0, state.last);
            return null;
        }
        String nextId = firstTarget(out);
        String resumeCandidate = null;
        if (tool.requiresApproval()) {
            if (out.size() > 1 || stopAt != null) {
                String msg = "需要审批的工具节点暂不支持多路分支或并行分支：「" + tool.name() + "」";
                ctx.step("TOOL", tool.name(), "FAILED", AiRules.maskSensitive(AiJson.toJson(args)), msg, 0, msg);
                return ExecResult.failed(msg);
            }
            resumeCandidate = buildResume(ctx, current, nextId, vars);
        }
        AiCapabilityExecutor.Outcome outcome = executor.execute(ctx.cctx, tool, args, ctx.agentId, resumeCandidate);
        int dur = (int) (System.currentTimeMillis() - t0);
        if ("PENDING_APPROVAL".equals(outcome.status())) {
            ctx.step("APPROVAL", tool.name(), "WAITING_APPROVAL", AiRules.maskSensitive(AiJson.toJson(args)),
                    outcome.text(), dur, null);
            return ExecResult.waiting(outcome.text(), outcome.approvalId(), resumeCandidate);
        }
        state.last = "SUCCESS".equals(outcome.status()) ? outcome.resultJson() : outcome.text();
        ctx.step("TOOL", tool.name(), outcome.status(), AiRules.maskSensitive(AiJson.toJson(args)),
                AiRules.truncate(AiRules.maskSensitive(state.last), 4000), outcome.durationMs(),
                outcome.success() ? null : outcome.text());
        vars.put(current, state.last);
        putAlias(config, vars, state.last);
        return null;
    }

    private static String matchConditionRoute(JsonNode groups, String input, Map<String, Object> vars) {
        for (JsonNode group : groups) {
            if (!group.isObject()) {
                continue;
            }
            JsonNode conditions = group.path("conditions");
            if (!conditions.isArray() || conditions.isEmpty()) {
                continue;
            }
            String logic = text(group, "logic", "AND").toUpperCase();
            boolean result = "AND".equals(logic);
            for (JsonNode cond : conditions) {
                boolean ok = evalConditionItem(cond, input, vars);
                result = "AND".equals(logic) ? result && ok : result || ok;
            }
            if (result) {
                return firstNonEmpty(text(group, "id", ""), text(group, "routeId", ""));
            }
        }
        return "";
    }

    private static boolean evalConditionItem(JsonNode cond, String input, Map<String, Object> vars) {
        if (!cond.isObject()) {
            return false;
        }
        String left = AiWorkflowOps.operand(text(cond, "left", ""), input, vars, true);
        String right = AiWorkflowOps.operand(text(cond, "right", text(cond, "value", "")), input, vars, false);
        String rawOp = firstNonEmpty(text(cond, "op", ""), text(cond, "operator", ""), "eq");
        String op = rawOp.toLowerCase();
        return switch (op) {
            case "eq", "==", "equals" -> left.equals(right);
            case "ne", "!=", "not_equals" -> !left.equals(right);
            case "contains" -> left.contains(right);
            case "not_contains" -> !left.contains(right);
            case "starts_with" -> left.startsWith(right);
            case "ends_with" -> left.endsWith(right);
            case "gt", ">" -> compareValues(left, right) > 0;
            case "lt", "<" -> compareValues(left, right) < 0;
            case "gte", ">=" -> compareValues(left, right) >= 0;
            case "lte", "<=" -> compareValues(left, right) <= 0;
            case "empty", "is_empty" -> left.isBlank();
            case "not_empty", "is_not_empty" -> !left.isBlank();
            case "in" -> {
                boolean found = false;
                for (String part : right.split("[,，\\n]")) {
                    if (left.equals(part.trim())) {
                        found = true;
                        break;
                    }
                }
                yield found;
            }
            case "regex", "matches" -> {
                try {
                    yield java.util.regex.Pattern.compile(right).matcher(left).find();
                } catch (Exception e) {
                    yield false;
                }
            }
            default -> left.contains(right);
        };
    }

    private static AiWorkflowGraph.Edge pickRouteEdge(List<AiWorkflowGraph.Edge> out, String route,
                                                      String defaultRoute) {
        AiWorkflowGraph.Edge hit = matchRouteEdge(out, route);
        if (hit != null) {
            return hit;
        }
        AiWorkflowGraph.Edge fallback = matchRouteEdge(out, defaultRoute);
        if (fallback != null) {
            return fallback;
        }
        return out.stream().filter(AiWorkflowGraph.Edge::isDefault).findFirst().orElse(null);
    }

    private static AiWorkflowGraph.Edge matchRouteEdge(List<AiWorkflowGraph.Edge> out, String label) {
        if (label == null || label.isBlank()) {
            return null;
        }
        String key = label.trim();
        for (AiWorkflowGraph.Edge edge : out) {
            if (key.equalsIgnoreCase(edge.condition()) || key.equalsIgnoreCase(edge.id())
                    || key.equalsIgnoreCase(edge.target())) {
                return edge;
            }
        }
        return null;
    }

    private void runApproval(RunCtx ctx, JsonNode node, JsonNode config, String current,
                             List<AiWorkflowGraph.Edge> out, Map<String, Object> vars, NodeState state, NodeStep next) {
        String title = firstNonEmpty(text(config, "approvalTitle", ""), text(config, "title", ""),
                text(node, "name", "人工确认"));
        String summary = AiRules.renderTemplate(
                firstNonEmpty(text(config, "approvalSummary", ""), text(config, "prompt", ""),
                        text(config, "summary", ""), "{{last}}"), ctx.input, vars);
        String nextId = firstTarget(out);
        String resume = buildResume(ctx, current, nextId, vars);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("nodeId", current);
        params.put("summary", AiRules.truncate(summary, 1500));
        String approverMode = text(config, "approverMode", "").toUpperCase();
        List<String> approverUsers = new ArrayList<>();
        JsonNode approversNode = config.path("approvers");
        if (approversNode.isArray()) {
            for (JsonNode item : approversNode) {
                if (item.isObject()) {
                    String uname = firstNonEmpty(text(item, "username", ""), text(item, "id", ""));
                    if (!uname.isBlank()) {
                        approverUsers.add(uname);
                    }
                } else if (!item.asText("").isBlank()) {
                    approverUsers.add(item.asText(""));
                }
            }
        }
        if (approverUsers.isEmpty()) {
            approverUsers.addAll(listValues(config, "approverUsers"));
        }
        List<String> approverRoles = listValues(config, "approverRoles");
        if (approverRoles.isEmpty()) {
            approverRoles.addAll(listValues(config, "roles"));
        }
        List<String> approverPosts = listValues(config, "approverPosts");
        if (approverPosts.isEmpty()) {
            approverPosts.addAll(listValues(config, "posts"));
        }
        boolean hasAssignedConfig = !approverUsers.isEmpty() || !approverRoles.isEmpty() || !approverPosts.isEmpty();
        if (approverMode.isBlank()) {
            approverMode = hasAssignedConfig ? "ASSIGNED" : "RUNNER";
        }
        List<Long> resolvedIds = new ArrayList<>();
        if ("ASSIGNED".equals(approverMode)) {
            resolvedIds = resolveApproverIds(ctx.tenantId, approverUsers, approverRoles, approverPosts);
            if (resolvedIds.isEmpty()) {
                String msg = "人工确认节点未解析到有效审批人，请检查审批人用户名/角色/岗位配置";
                ctx.step("APPROVAL", title, "FAILED", null, null, 0, msg);
                next.terminal = ExecResult.failed(msg);
                return;
            }
        }
        params.put("approverMode", approverMode);
        params.put("approverUsers", approverUsers);
        params.put("approverRoles", approverRoles);
        params.put("approverPosts", approverPosts);
        params.put("approverUserIds", resolvedIds);
        params.put("allowRunnerApprove", config.path("allowRunnerApprove").asBoolean(true));
        params.put("onTimeout", firstNonEmpty(text(config, "approvalOnTimeout", ""), text(config, "onTimeout", ""),
                "fail"));
        String notifyUrl = firstNonEmpty(text(config, "notifyWebhookUrl", ""), text(config, "notifyWebhookURL", ""),
                text(config, "notifyWebhookUrl", ""));
        if (!notifyUrl.isBlank()) {
            params.put("notifyWebhookUrl", notifyUrl);
            params.put("notifyWebhookFormat", text(config, "notifyWebhookFormat", "standard"));
        }
        Long approverId = resolvedIds.isEmpty() ? null : resolvedIds.get(0);
        String paramsJson = AiJson.toJson(params);
        long approvalId = org.flowengine.workai.domain.service.AiIds.next();
        LocalDateTime now = LocalDateTime.now();
        long timeoutSeconds = firstLong(config, "approvalTimeoutSeconds", firstLong(config, "timeoutSeconds", 0));
        LocalDateTime expireAt = timeoutSeconds > 0
                ? now.plusSeconds(Math.min(timeoutSeconds, 2_592_000L)) : now.plusHours(24);
        chatRepo.insertApproval(ctx.tenantId, new Approval(approvalId, ctx.cctx.runId(), ctx.cctx.conversationId(),
                ctx.cctx.messageId(), ctx.cctx.userId(), ctx.cctx.deptId(), ctx.agentId, "workflow.confirm",
                AiRules.truncate(title, 100), paramsJson, AiRules.digest(paramsJson),
                AiRules.truncate("人工确认节点：" + AiRules.maskSensitive(summary), 900), "PENDING",
                approverId, null, null, null, null, expireAt, resume, now));
        if (!notifyUrl.isBlank()) {
            notifyApprovalWebhook(ctx, notifyUrl, text(config, "notifyWebhookFormat", "standard"),
                    text(config, "notifyWebhookSecret", ""), approvalId, title, summary);
        }
        ctx.step("APPROVAL", title, "WAITING_APPROVAL", AiRules.truncate(AiRules.maskSensitive(summary), 1000),
                "等待人工确认", 0, null);
        next.terminal = ExecResult.waiting(
                "流程已暂停，等待人工确认（审批单号 " + approvalId + "）：" + AiRules.truncate(summary, 500),
                approvalId, resume);
    }

    /** 审批人解析：支持直接用户 ID、用户名/昵称、角色 ID/名称、岗位 ID/名称，仅保留租户内启用用户 */
    private List<Long> resolveApproverIds(String tenantId, List<String> users, List<String> roles,
                                         List<String> posts) {
        List<Long> directIds = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (String raw : users) {
            String item = raw == null ? "" : raw.trim();
            if (item.isEmpty()) {
                continue;
            }
            if (item.matches("\\d+")) {
                directIds.add(Long.valueOf(item));
            } else {
                names.add(item);
            }
        }
        LinkedHashSet<Long> resolved = new LinkedHashSet<>();
        resolved.addAll(modelRepo.findActiveUserIdsByIds(tenantId, directIds));
        resolved.addAll(modelRepo.findActiveUserIdsByNames(tenantId, names));
        resolved.addAll(modelRepo.findActiveUserIdsByRoleKeys(tenantId, roles));
        resolved.addAll(modelRepo.findActiveUserIdsByPostKeys(tenantId, posts));
        return new ArrayList<>(resolved);
    }

    private static List<String> listValues(JsonNode config, String key) {
        JsonNode node = config.path(key);
        List<String> out = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (!item.asText("").isBlank()) {
                    out.add(item.asText(""));
                }
            }
        } else if (node.isTextual()) {
            for (String line : node.asText("").split("\\r?\\n")) {
                if (!line.isBlank()) {
                    out.add(line.trim());
                }
            }
        }
        return out;
    }

    private void notifyApprovalWebhook(RunCtx ctx, String url, String format, String secret,
                                       long approvalId, String title, String summary) {
        try {
            URI uri = AiWorkflowOps.safeHttpUri(url);
            String text = "待确认：" + title + "（审批单 " + approvalId + "）\n" + AiRules.truncate(summary, 500);
            Map<String, Object> body = new LinkedHashMap<>();
            String fmt = format == null ? "standard" : format.toLowerCase();
            switch (fmt) {
                case "feishu" -> body.put("msg_type", "text");
                case "dingtalk" -> body.put("msgtype", "text");
                case "wecom" -> body.put("msgtype", "text");
                default -> body.put("event", "approval.pending");
            }
            body.put("text", Map.of("content", text));
            if ("standard".equals(fmt)) {
                body.put("approvalId", approvalId);
                body.put("title", title);
                body.put("content", text);
            } else if ("feishu".equals(fmt)) {
                body.put("content", Map.of("text", text));
            } else {
                body.put("text", Map.of("content", text));
            }
            body.put("timestamp", System.currentTimeMillis() / 1000);
            String payload = AiJson.toJson(body);
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
            if (secret != null && !secret.isBlank()) {
                String sign;
                synchronized (HMAC) {
                    HMAC.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),
                            "HmacSHA256"));
                    sign = java.util.HexFormat.of().formatHex(HMAC.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
                }
                builder.header("X-Sign", sign);
            }
            HTTP.send(builder.build(), HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            ctx.step("APPROVAL", title, "FAILED", null, "审批通知发送失败：" + AiRules.truncate(e.getMessage(), 120), 0,
                    null);
        }
    }

    private record ForkResult(String join, ExecResult failure) {
    }

    private ExecResult runParallelMap(RunCtx ctx, AiWorkflowGraph graph, JsonNode config, String name, String current,
                                      List<AiWorkflowGraph.Edge> out, Map<String, Object> vars, NodeState state) {
        long t0 = System.currentTimeMillis();
        String expr = firstNonEmpty(text(config, "parallelItemsExpr", ""), text(config, "itemsExpression", ""));
        List<Object> items = expr.isBlank() ? new ArrayList<>()
                : AiWorkflowOps.asList(AiWorkflowOps.raw(expr, ctx.input, vars));
        int maxItems = Math.max(1, Math.min(100, config.path("parallelMaxItems").asInt(20)));
        if (items.size() > maxItems) {
            return failNode(ctx, "PARALLEL", name, "动态映射元素数量 " + items.size() + " 超过上限 " + maxItems);
        }
        String itemAlias = firstNonEmpty(text(config, "parallelItemAlias", ""), text(config, "itemAlias", ""), "item");
        String indexAlias = firstNonEmpty(text(config, "parallelIndexAlias", ""), text(config, "indexAlias", ""),
                "index");
        String join = firstNonEmpty(text(config, "parallelJoinNodeId", ""), text(config, "joinNodeId", ""));
        String entry = out.get(0).target();
        int concurrency = Math.max(1, Math.min(32, config.path("parallelMaxConcurrency").asInt(
                config.path("maxConcurrency").asInt(4))));
        String failureMode = firstNonEmpty(text(config, "parallelFailureMode", ""), text(config, "failureMode", ""),
                "FAIL_FAST").toUpperCase();
        boolean failFast = !"CONTINUE".equals(failureMode);
        String stopAt = join.isBlank() || join.equals(entry) ? null : join;
        Semaphore gate = new Semaphore(concurrency);
        Map<String, Object> baseConv = new LinkedHashMap<>(ctx.conversationValues);
        Map<String, Object> accumConv = new LinkedHashMap<>(baseConv);
        List<Future<BranchOutcome>> futures = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            Map<String, Object> copy = new LinkedHashMap<>(vars);
            Object item = items.get(i);
            int index = i;
            copy.put(itemAlias, item);
            copy.put(indexAlias, index);
            futures.add(FORK_EXECUTOR.submit(() -> {
                gate.acquire();
                try {
                    RunCtx child = childCtx(ctx, current + ":item:" + index);
                    ExecResult result = execFlow(child, graph, entry, copy, stopAt, 0);
                    ctx.addTokens((int) child.promptTokens.get(), (int) child.completionTokens.get());
                    return new BranchOutcome(result, copy);
                } finally {
                    gate.release();
                }
            }));
        }
        List<Object> outputs = new ArrayList<>();
        List<Map<String, Object>> summaries = new ArrayList<>();
        int succeeded = 0;
        ExecResult firstFailure = null;
        for (int i = 0; i < futures.size(); i++) {
            BranchOutcome branch;
            try {
                branch = futures.get(i).get();
            } catch (Exception e) {
                Thread.currentThread().interrupt();
                if (failFast) {
                    futures.forEach(f -> f.cancel(true));
                }
                return failNode(ctx, "PARALLEL", name, "动态映射分支执行异常：" + e.getMessage());
            }
            ExecResult r = branch.result();
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("index", i);
            summary.put("entryNodeId", entry);
            if (!"SUCCESS".equals(r.status())) {
                if ("WAITING_APPROVAL".equals(r.status()) || "PAUSED".equals(r.status())) {
                    r = ExecResult.failed("并行分支内暂不支持等待审批或暂停的节点");
                }
                summary.put("status", "FAILED");
                summary.put("message", r.error() == null ? r.status() : r.error());
                summaries.add(summary);
                if (firstFailure == null) {
                    firstFailure = r;
                }
                if (failFast) {
                    for (int k = i + 1; k < futures.size(); k++) {
                        futures.get(k).cancel(true);
                    }
                    return failNode(ctx, "PARALLEL", name, r.error() == null ? r.status() : r.error());
                }
                continue;
            }
            succeeded++;
            Object outValue = r.answer() == null || r.answer().isBlank() ? r.last() : r.answer();
            outputs.add(outValue == null ? "" : outValue);
            summary.put("status", "SUCCESS");
            summary.put("output", outValue);
            summaries.add(summary);
            mergeBranchVars(vars, branch.vars(), itemAlias, indexAlias);
            reduceConversationBranch(ctx, baseConv, accumConv, branch.vars());
            ctx.conversationValues.clear();
            ctx.conversationValues.putAll(accumConv);
            ctx.writeConversationVars(vars);
        }
        String json = AiJson.toJson(outputs);
        vars.put(current, json);
        vars.put("last", json);
        state.last = json;
        putAlias(config, vars, json);
        ctx.step("PARALLEL", name, succeeded + "/" + items.size(), null,
                AiRules.truncate(json, 2000), (int) (System.currentTimeMillis() - t0), null);
        return null;
    }

    private RunCtx childCtx(RunCtx ctx, String scope) {
        RunCtx child = new RunCtx(ctx.tenantId, ctx.cctx.userId(), ctx.cctx.deptId(), ctx.cctx.admin(), ctx.ip,
                ctx.workflowId, ctx.graphJson, ctx.defaultModelId, ctx.input, ctx.cctx.runId(),
                ctx.cctx.conversationId(), ctx.cctx.messageId(), ctx.agentId, scopedKey(ctx, scope));
        child.seq = ctx.seq;
        child.depth = ctx.depth + 1;
        child.mocks.putAll(ctx.mocks);
        ctx.copyConversationTo(child);
        child.bind(chatRepo);
        return child;
    }

    private ForkResult runFork(RunCtx ctx, AiWorkflowGraph graph, JsonNode node, List<AiWorkflowGraph.Edge> out,
                               Map<String, Object> vars, NodeState state) {
        JsonNode config = node.path("config");
        String nodeId = node.path("id").asText("");
        List<String> targets = new ArrayList<>();
        for (AiWorkflowGraph.Edge edge : out) {
            if (!targets.contains(edge.target())) {
                targets.add(edge.target());
            }
        }
        String configuredJoin = firstNonEmpty(text(config, "parallelJoinNodeId", ""),
                text(config, "joinNodeId", ""));
        String join = !configuredJoin.isBlank() ? configuredJoin : graph.findJoin(targets);
        if (join != null && targets.contains(join)) {
            join = null;
        }
        int concurrency = Math.max(1, Math.min(32, config.path("parallelMaxConcurrency").asInt(
                config.path("maxConcurrency").asInt(4))));
        String failureMode = firstNonEmpty(text(config, "parallelFailureMode", ""), text(config, "failureMode", ""),
                "FAIL_FAST").toUpperCase();
        boolean failFast = !"CONTINUE".equals(failureMode);
        ctx.step("PARALLEL", text(node, "name", "并行分支"), "SUCCESS", null,
                "并行 → " + String.join("、", targets), 0, null);
        Semaphore gate = new Semaphore(concurrency);
        final String branchJoin = join;
        Map<String, Object> baseConv = new LinkedHashMap<>(ctx.conversationValues);
        Map<String, Object> accumConv = new LinkedHashMap<>(baseConv);
        List<Future<BranchOutcome>> futures = new ArrayList<>();
        List<Map<String, Object>> branchVars = new ArrayList<>();
        for (String target : targets) {
            Map<String, Object> copy = new LinkedHashMap<>(vars);
            branchVars.add(copy);
            futures.add(FORK_EXECUTOR.submit(() -> {
                gate.acquire();
                try {
                    RunCtx child = childCtx(ctx, nodeId + ":branch:" + target);
                    ExecResult result = execFlow(child, graph, target, copy, branchJoin, 0);
                    ctx.addTokens((int) child.promptTokens.get(), (int) child.completionTokens.get());
                    return new BranchOutcome(result, copy);
                } finally {
                    gate.release();
                }
            }));
        }
        List<Map<String, Object>> summaries = new ArrayList<>();
        ExecResult firstFailure = null;
        for (int i = 0; i < futures.size(); i++) {
            BranchOutcome branch;
            try {
                branch = futures.get(i).get();
            } catch (Exception e) {
                Thread.currentThread().interrupt();
                String msg = "并行分支执行异常：" + AiRules.truncate(String.valueOf(e.getMessage()), 200);
                ctx.step("ERROR", "并行分支", "FAILED", null, null, 0, msg);
                return new ForkResult(null, ExecResult.failed(msg));
            }
            ExecResult r = branch.result();
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("index", i);
            summary.put("entryNodeId", targets.get(i));
            if ("FAILED".equals(r.status()) || "WAITING_APPROVAL".equals(r.status())
                    || "PAUSED".equals(r.status())) {
                String msg = "WAITING_APPROVAL".equals(r.status()) || "PAUSED".equals(r.status())
                        ? "并行分支内暂不支持等待审批或暂停的节点"
                        : (r.error() == null ? r.status() : r.error());
                summary.put("status", "FAILED");
                summary.put("message", msg);
                summaries.add(summary);
                if (firstFailure == null) {
                    firstFailure = ExecResult.failed(msg);
                }
                if (failFast) {
                    for (int k = i + 1; k < futures.size(); k++) {
                        futures.get(k).cancel(true);
                    }
                    ctx.step("ERROR", "并行分支", "FAILED", null, null, 0, msg);
                    return new ForkResult(null, ExecResult.failed(msg));
                }
                continue;
            }
            summary.put("status", "SUCCESS");
            summary.put("output", r.answer() == null ? r.last() : r.answer());
            summaries.add(summary);
            if (r.answer() != null && !r.answer().isBlank()) {
                state.answer = r.answer();
            }
            if (r.last() != null && !r.last().isBlank()) {
                state.last = r.last();
            }
            mergeBranchVars(vars, branchVars.get(i), null, null);
            reduceConversationBranch(ctx, baseConv, accumConv, branchVars.get(i));
            ctx.conversationValues.clear();
            ctx.conversationValues.putAll(accumConv);
            ctx.writeConversationVars(vars);
        }
        String summaryJson = AiJson.toJson(summaries);
        vars.put(node.path("id").asText(""), summaryJson);
        if (firstFailure != null) {
            state.last = summaryJson;
        }
        if (join != null) {
            ctx.step("JOIN", "并行汇合", "SUCCESS", null, "汇合 → " + join, 0, null);
        }
        return new ForkResult(join, null);
    }

    private record BranchOutcome(ExecResult result, Map<String, Object> vars) {
    }

    private static final Object NO_CONV_CHANGE = new Object();

    private static Object branchConversationValue(Map<String, Object> branchVars, Map<String, Object> baseConv,
                                                  String name) {
        Object baseVal = baseConv.get(name);
        Object baseKeyVal = branchVars.get(name);
        Object convKeyVal = branchVars.get("conversation." + name);
        boolean baseChanged = !java.util.Objects.equals(baseKeyVal, baseVal);
        boolean convChanged = !java.util.Objects.equals(convKeyVal, baseVal);
        if (convChanged) {
            return convKeyVal;
        }
        if (baseChanged) {
            return baseKeyVal;
        }
        Object conv = branchVars.get("conversation");
        if (conv instanceof Map<?, ?> map && map.containsKey(name)) {
            Object mapVal = map.get(name);
            if (!java.util.Objects.equals(mapVal, baseVal)) {
                return mapVal;
            }
        }
        return NO_CONV_CHANGE;
    }

    private void reduceConversationBranch(RunCtx ctx, Map<String, Object> baseConv, Map<String, Object> accumConv,
                                          Map<String, Object> branchVars) {
        if (ctx.conversationDefs.isEmpty()) {
            return;
        }
        for (ConversationVarDef def : ctx.conversationDefs.values()) {
            Object branchVal = branchConversationValue(branchVars, baseConv, def.name());
            if (branchVal == NO_CONV_CHANGE) {
                continue;
            }
            Object baseVal = baseConv.get(def.name());
            Object current = accumConv.get(def.name());
            Object merged = switch (def.reducer()) {
                case "APPEND" -> appendConversationValue(current, baseVal, branchVal);
                case "SUM" -> sumConversationValue(current, baseVal, branchVal);
                case "MAX" -> minMaxConversationValue(current, branchVal, true);
                case "MIN" -> minMaxConversationValue(current, branchVal, false);
                case "MERGE" -> mergeMapConversationValue(current, baseVal, branchVal);
                default -> branchVal;
            };
            accumConv.put(def.name(), merged);
        }
    }

    private static Object appendConversationValue(Object current, Object baseVal, Object branchVal) {
        Object delta;
        if (baseVal instanceof List<?> baseList && branchVal instanceof List<?> branchList) {
            boolean prefix = branchList.size() >= baseList.size();
            if (prefix) {
                for (int i = 0; i < baseList.size(); i++) {
                    if (!java.util.Objects.equals(baseList.get(i), branchList.get(i))) {
                        prefix = false;
                        break;
                    }
                }
            }
            delta = prefix ? new ArrayList<>(branchList.subList(baseList.size(), branchList.size()))
                    : new ArrayList<>(branchList);
        } else if (baseVal instanceof String baseStr && branchVal instanceof String branchStr
                && branchStr.startsWith(baseStr)) {
            delta = branchStr.substring(baseStr.length());
        } else {
            delta = branchVal;
        }
        if (delta instanceof List<?> deltaList) {
            List<Object> out = new ArrayList<>();
            if (current instanceof List<?> curList) {
                out.addAll(curList);
            } else if (current != null) {
                out.add(current);
            }
            out.addAll(deltaList);
            return out;
        }
        if (delta instanceof String deltaStr) {
            if (current == null) {
                return deltaStr;
            }
            return current instanceof String curStr ? curStr + deltaStr : current;
        }
        return delta == null ? current : delta;
    }

    private static double conversationNumber(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value == null ? "0" : value).trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static Object sumConversationValue(Object current, Object baseVal, Object branchVal) {
        double delta = conversationNumber(branchVal) - conversationNumber(baseVal);
        double merged = conversationNumber(current) + delta;
        return merged == Math.rint(merged) ? (Object) (long) merged : (Object) merged;
    }

    private static Object minMaxConversationValue(Object current, Object branchVal, boolean max) {
        if (current == null) {
            return branchVal;
        }
        double a = conversationNumber(current);
        double b = conversationNumber(branchVal);
        return (max ? b > a : b < a) ? branchVal : current;
    }

    private static Object mergeMapConversationValue(Object current, Object baseVal, Object branchVal) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (current instanceof Map<?, ?> curMap) {
            curMap.forEach((k, v) -> out.put(String.valueOf(k), v));
        } else if (baseVal instanceof Map<?, ?> baseMap) {
            baseMap.forEach((k, v) -> out.put(String.valueOf(k), v));
        }
        Map<String, Object> base = new LinkedHashMap<>();
        if (baseVal instanceof Map<?, ?> baseMap) {
            baseMap.forEach((k, v) -> base.put(String.valueOf(k), v));
        }
        if (branchVal instanceof Map<?, ?> branchMap) {
            branchMap.forEach((k, v) -> {
                String key = String.valueOf(k);
                if (!base.containsKey(key) || !java.util.Objects.equals(base.get(key), v)) {
                    out.put(key, v);
                }
            });
            for (String key : base.keySet()) {
                if (!branchMap.containsKey(key)) {
                    out.remove(key);
                }
            }
        }
        return out;
    }

    private static void mergeBranchVars(Map<String, Object> target, Map<String, Object> source, String itemAlias,
                                        String indexAlias) {
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            if ("input".equals(key) || "item".equals(key) || "index".equals(key)
                    || (itemAlias != null && itemAlias.equals(key))
                    || (indexAlias != null && indexAlias.equals(key))) {
                continue;
            }
            target.put(key, entry.getValue());
        }
    }

    private String buildResume(RunCtx ctx, String pendingNodeId, String nextNodeId, Map<String, Object> vars) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("workflowId", ctx.workflowId);
        state.put("graphJson", ctx.graphJson);
        state.put("modelId", ctx.defaultModelId);
        state.put("input", ctx.input);
        state.put("vars", vars);
        state.put("pendingNodeId", pendingNodeId);
        state.put("nextNodeId", nextNodeId == null ? "" : nextNodeId);
        return AiJson.toJson(state);
    }

    private ExecResult pauseState(RunCtx ctx, String answer, String last, String nextNodeId,
                                  Map<String, Object> vars) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("workflowId", ctx.workflowId);
        state.put("graphJson", ctx.graphJson);
        state.put("modelId", ctx.defaultModelId);
        state.put("input", ctx.input);
        state.put("vars", vars);
        state.put("nextNodeId", nextNodeId);
        return ExecResult.paused(answer, last, nextNodeId, AiJson.toJson(state));
    }

    public ModelConnection resolveConn(String tenantId, Long modelId) {
        ModelConnection conn = modelId != null && modelId > 0 ? modelRepo.findConnection(tenantId, modelId)
                : modelRepo.findDefaultConnection(tenantId, "CHAT");
        if (conn == null) {
            return null;
        }
        if (!"0".equals(conn.model().status()) || !"0".equals(conn.provider().provider().status())) {
            return null;
        }
        return conn;
    }

    private ExecResult fail(RunCtx ctx, String message) {
        ctx.step("ERROR", "工作流", "FAILED", null, null, 0, message);
        return ExecResult.failed(message);
    }

    private static String firstTarget(List<AiWorkflowGraph.Edge> out) {
        return out.isEmpty() ? "" : out.get(0).target();
    }

    private static long firstLong(JsonNode n, String field, long def) {
        if (n == null) {
            return def;
        }
        JsonNode v = n.path(field);
        return v.isNumber() ? v.asLong(def) : v.asLong(def);
    }

    private static String text(JsonNode n, String field, String def) {
        if (n == null) {
            return def;
        }
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? def : v.asText(def);
    }

    private static Object renderArg(JsonNode n, String input, Map<String, Object> vars) {
        if (n == null || n.isNull()) {
            return null;
        }
        if (n.isTextual()) {
            return AiRules.renderTemplate(n.asText(), input, vars);
        }
        if (n.isObject()) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> e : n.properties()) {
                m.put(e.getKey(), renderArg(e.getValue(), input, vars));
            }
            return m;
        }
        if (n.isArray()) {
            List<Object> list = new ArrayList<>();
            for (JsonNode item : n) {
                list.add(renderArg(item, input, vars));
            }
            return list;
        }
        if (n.isIntegralNumber()) {
            return n.asLong();
        }
        if (n.isFloatingPointNumber()) {
            return n.asDouble();
        }
        if (n.isBoolean()) {
            return n.asBoolean();
        }
        return n.asText();
    }
}



