package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.model.ai.AiModels.Workflow;
import org.flowengine.workai.domain.model.ai.AiModels.WorkflowVersion;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.port.AiModelAgentRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 工作流管理：节点式编排 JSON 校验、发布版本、测试运行、按高频问题一键生成草稿。 */
@Service
public class AiWorkflowAppService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> NODE_TYPES = Set.of("START", "LLM", "TOOL", "KNOWLEDGE", "CONDITION",
            "ASSIGN", "APPROVAL", "ANSWER", "END", "SKILL", "USER_INPUT", "INTERACTION", "PAGE_ACTION",
            "SUB_WORKFLOW", "HTTP_REQUEST", "MCP_CALL", "KNOWLEDGE_WRITE", "INTENT", "LOOP", "PARALLEL",
            "VARIABLE_AGGREGATE", "LIST_PROCESS", "CODE", "FILE_INPUT", "FILE_OUTPUT", "DOCUMENT_EXTRACT",
            "PARAM_EXTRACT", "TEMPLATE_TRANSFORM");
    private static final int MAX_NODES = 40;

    private final AiContentRepository contentRepo;
    private final AiModelAgentRepository modelRepo;
    private final AiChatRepository chatRepo;
    private final AiWorkflowEngine engine;

    public AiWorkflowAppService(AiContentRepository contentRepo, AiModelAgentRepository modelRepo,
                                AiChatRepository chatRepo, AiWorkflowEngine engine) {
        this.contentRepo = contentRepo;
        this.modelRepo = modelRepo;
        this.chatRepo = chatRepo;
        this.engine = engine;
    }

    public List<Map<String, Object>> list(AiContext ctx) {
        return contentRepo.listWorkflows(ctx.tenantId()).stream().map(AiWorkflowAppService::view).toList();
    }

    public Map<String, Object> get(AiContext ctx, Long id) {
        Workflow w = require(ctx.tenantId(), id);
        Map<String, Object> m = view(w);
        m.put("versions", versions(ctx, id));
        return m;
    }

    public Map<String, Object> save(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Workflow old = id == null ? null : require(tenant, id);
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 80) {
            throw new ServiceException("[AI_WF_001] 工作流名称不能为空且不超过 80 字");
        }
        String graphJson = body.containsKey("graph") ? AiJson.toJson(body.get("graph"))
                : AiJson.str(body, "graphJson", old == null ? "{}" : old.graphJson());
        graphJson = validateGraph(graphJson);
        Long modelId = body.containsKey("modelId") ? AiJson.longVal(body, "modelId")
                : old == null ? null : old.modelId();
        if (modelId != null && modelRepo.listModels(tenant, null, null).stream().noneMatch(m -> m.id().equals(modelId))) {
            throw new ServiceException("[AI_WF_002] 所选默认模型不存在或已删除");
        }
        String description = AiJson.str(body, "description", old == null ? "" : old.description());
        String status = old == null ? "DRAFT" : old.status();
        if (old != null && body.containsKey("status") && List.of("DRAFT", "OFFLINE").contains(
                AiJson.trimStr(body, "status").toUpperCase())) {
            status = AiJson.trimStr(body, "status").toUpperCase();
        }
        Workflow w = new Workflow(id, AiRules.truncate(name, 80), AiRules.truncate(description, 500), modelId,
                graphJson, status, old == null ? 0 : old.version(), old == null ? null : old.publishedVersionId(),
                LocalDateTime.now());
        Workflow saved = old == null ? contentRepo.insertWorkflow(tenant, ctx.userId(), w)
                : (contentRepo.updateWorkflow(tenant, ctx.userId(), w) > 0 ? w : null);
        if (saved == null) {
            throw new ServiceException("[AI_WF_003] 工作流不存在或已删除");
        }
        return view(require(tenant, saved.id()));
    }

    public void delete(AiContext ctx, Long id) {
        if (contentRepo.deleteWorkflow(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_WF_003] 工作流不存在或已删除");
        }
    }

    public Map<String, Object> publish(AiContext ctx, Long id, String note) {
        String tenant = ctx.tenantId();
        Workflow w = require(tenant, id);
        String graphJson = validateGraph(w.graphJson());
        int versionNo = w.version() + 1;
        WorkflowVersion v = contentRepo.insertWorkflowVersion(tenant, ctx.userId(), id, versionNo, graphJson,
                w.modelId(), AiRules.truncate(note == null ? "" : note.trim(), 200));
        contentRepo.updateWorkflowPublished(tenant, ctx.userId(), id, versionNo, v.id());
        return versionView(v);
    }

    public List<Map<String, Object>> versions(AiContext ctx, Long id) {
        return contentRepo.listWorkflowVersions(ctx.tenantId(), id).stream().map(AiWorkflowAppService::versionView)
                .toList();
    }

    /** 回滚到历史版本：把该版本图重新发布为一个新版本，并同步回当前草稿。 */
    public Map<String, Object> rollbackVersion(AiContext ctx, Long id, Long versionId) {
        String tenant = ctx.tenantId();
        Workflow w = require(tenant, id);
        WorkflowVersion target = contentRepo.findWorkflowVersion(tenant, versionId);
        if (target == null || !id.equals(target.workflowId())) {
            throw new ServiceException("[AI_WF_021] 历史版本不存在或不属于当前工作流");
        }
        String graphJson = validateGraph(target.graphJson());
        int versionNo = w.version() + 1;
        String note = "回滚至 v" + target.versionNo();
        WorkflowVersion v = contentRepo.insertWorkflowVersion(tenant, ctx.userId(), id, versionNo, graphJson,
                target.modelId(), note);
        Workflow rolled = new Workflow(id, w.name(), w.description(), target.modelId(), graphJson, w.status(),
                versionNo, v.id(), LocalDateTime.now());
        if (contentRepo.updateWorkflow(tenant, ctx.userId(), rolled) == 0) {
            throw new ServiceException("[AI_WF_003] 工作流不存在或已删除");
        }
        contentRepo.updateWorkflowPublished(tenant, ctx.userId(), id, versionNo, v.id());
        return versionView(v);
    }

    public Map<String, Object> testRun(AiContext ctx, Long workflowId, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Workflow w = require(tenant, workflowId);
        String input = AiJson.trimStr(body, "input");
        if (input.isEmpty()) {
            throw new ServiceException("[AI_WF_004] 请输入测试输入");
        }
        if (input.length() > 4000) {
            throw new ServiceException("[AI_WF_005] 测试输入不能超过 4000 字");
        }
        boolean draft = AiJson.boolVal(body, "draft", false);
        boolean singleStep = AiJson.boolVal(body, "singleStep", false);
        String stateJson = AiJson.trimStr(body, "state");
        String graph = w.graphJson();
        Long modelId = w.modelId();
        if (!draft && w.publishedVersionId() != null) {
            WorkflowVersion v = contentRepo.findWorkflowVersion(tenant, w.publishedVersionId());
            if (v != null) {
                graph = v.graphJson();
                modelId = v.modelId() == null ? modelId : v.modelId();
            }
        }
        String startNodeId = null;
        Map<String, Object> vars = new LinkedHashMap<>();
        if (!stateJson.isBlank()) {
            Map<String, Object> state = AiJson.map(stateJson);
            if (state != null && !state.isEmpty()) {
                String savedGraph = AiJson.str(state, "graphJson", "");
                if (!savedGraph.isBlank()) {
                    graph = savedGraph;
                }
                Long savedModel = AiJson.longVal(state, "modelId");
                if (savedModel != null) {
                    modelId = savedModel;
                }
                String savedInput = AiJson.str(state, "input", "");
                if (!savedInput.isBlank()) {
                    input = savedInput;
                }
                startNodeId = AiJson.str(state, "nextNodeId", "");
                Object savedVars = state.get("vars");
                if (savedVars instanceof Map<?, ?> vm) {
                    vm.forEach((k, v) -> {
                        if (k != null) {
                            vars.put(String.valueOf(k), v);
                        }
                    });
                }
            }
        }
        if (vars.isEmpty() && !input.isBlank()) {
            vars.put("input", input);
        }
        applyDebugOptions(body, vars);
        validateGraph(graph);
        long runId = AiIds.next();
        LocalDateTime now = LocalDateTime.now();
        long t0 = System.currentTimeMillis();
        chatRepo.insertRun(tenant, new Run(runId, null, null, null, null, workflowId, null, ctx.userId(), "WORKFLOW",
                null, "RUNNING", null, 0, 0, 0, BigDecimal.ZERO, 0, AiRules.truncate(input, 2000), null, stateJson,
                now, null));
        AiWorkflowEngine.WorkflowRun wr = engine.stepRun(tenant, ctx.userId(), ctx.deptId(), ctx.admin(), ctx.ip(),
                workflowId, graph, modelId, input, runId, startNodeId, vars, singleStep ? 1 : 0);
        int dur = (int) (System.currentTimeMillis() - t0);
        int total = wr.promptTokens() + wr.completionTokens();
        String runState = "PAUSED".equals(wr.status()) ? wr.stateJson() : null;
        chatRepo.updateRun(tenant, new Run(runId, null, null, null, null, workflowId, null, ctx.userId(), "WORKFLOW",
                null, wr.status(), wr.error(), wr.promptTokens(), wr.completionTokens(), total, BigDecimal.ZERO, dur,
                AiRules.truncate(input, 2000), AiRules.truncate(wr.content() == null ? "" : wr.content(), 8000),
                runState, now, LocalDateTime.now()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runId", String.valueOf(runId));
        out.put("status", wr.status());
        out.put("output", wr.content() == null ? "" : wr.content());
        out.put("approvalId", wr.approvalId() == null ? null : String.valueOf(wr.approvalId()));
        out.put("promptTokens", wr.promptTokens());
        out.put("completionTokens", wr.completionTokens());
        out.put("error", wr.error());
        out.put("nextNodeId", wr.nextNodeId());
        out.put("done", !"PAUSED".equals(wr.status()) && !"WAITING_APPROVAL".equals(wr.status()));
        out.put("state", runState);
        out.put("steps", chatRepo.listRunSteps(tenant, runId).stream().map(AiWorkflowAppService::stepView).toList());
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void applyDebugOptions(Map<String, Object> body, Map<String, Object> vars) {
        Map<String, Object> opts = new LinkedHashMap<>();
        Object rawOpts = body.get("debugOptions");
        if (rawOpts instanceof Map<?, ?> om) {
            om.forEach((k, v) -> {
                if (k != null) {
                    opts.put(String.valueOf(k), v);
                }
            });
        }
        Object inputParams = body.get("inputParams");
        if (inputParams instanceof Map<?, ?> ip && !ip.isEmpty()) {
            Map<String, Object> params = new LinkedHashMap<>();
            ip.forEach((k, v) -> {
                if (k != null) {
                    String key = String.valueOf(k);
                    params.put(key, v);
                    vars.putIfAbsent(key, v);
                }
            });
            vars.put("params", params);
        }
        Object overrides = opts.containsKey("variableOverrides") ? opts.get("variableOverrides")
                : body.get("variableOverrides");
        if (overrides instanceof Map<?, ?> om) {
            om.forEach((k, v) -> {
                if (k != null) {
                    vars.put(String.valueOf(k), v);
                }
            });
        }
        Object pinned = opts.containsKey("pinnedOutputs") ? opts.get("pinnedOutputs") : body.get("pinnedOutputs");
        if (pinned instanceof Map<?, ?> pm && !pm.isEmpty()) {
            Map<String, Object> mocks = new LinkedHashMap<>();
            pm.forEach((k, v) -> {
                if (k != null) {
                    mocks.put(String.valueOf(k), v);
                }
            });
            vars.put("__mocks", mocks);
        }
    }

    public Map<String, Object> createFromHot(AiContext ctx, Map<String, Object> body) {
        Workflow w = buildHotWorkflow(ctx, body, "由高频问题一键生成的草稿，请编辑提示词后发布");
        return view(contentRepo.insertWorkflow(ctx.tenantId(), ctx.userId(), w));
    }

    /** 流程进化：把高频只读路径一键固化为直达工作流并发布首个版本。 */
    public Map<String, Object> crystallizeFromHot(AiContext ctx, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Workflow w = buildHotWorkflow(ctx, body, "由高频问题一键固化并发布的直达流程");
        Workflow saved = contentRepo.insertWorkflow(tenant, ctx.userId(), w);
        publish(ctx, saved.id(), "流程进化一键固化");
        return view(require(tenant, saved.id()));
    }

    private Workflow buildHotWorkflow(AiContext ctx, Map<String, Object> body, String description) {
        String question = AiJson.trimStr(body, "question");
        if (question.isEmpty()) {
            throw new ServiceException("[AI_WF_006] 高频问题不能为空");
        }
        String name = "高频问题·" + AiRules.truncate(question.replaceAll("\\s+", " "), 40);
        Long modelId = AiJson.longVal(body, "modelId");
        Map<String, Object> llmConfig = new LinkedHashMap<>();
        llmConfig.put("prompt", "你是企业 OA 智能助手。请围绕以下高频问题给出标准化、结构清晰、可直接执行的回答，"
                + "必要时给出注意事项与操作步骤。\n\n高频问题参考：" + question + "\n\n用户输入：{{input}}");
        llmConfig.put("temperature", 0.5);
        llmConfig.put("maxTokens", 1500);
        llmConfig.put("next", "answer");
        List<Map<String, Object>> nodes = new ArrayList<>();
        nodes.add(node("start", "START", "开始", Map.of("next", "llm")));
        nodes.add(node("llm", "LLM", "标准化回答", llmConfig));
        nodes.add(node("answer", "ANSWER", "输出回复", Map.of("template", "{{last}}")));
        return new Workflow(null, AiRules.truncate(name, 80), description,
                modelId, AiJson.toJson(Map.of("nodes", nodes)), "DRAFT", 0, null, LocalDateTime.now());
    }

    private static Map<String, Object> node(String id, String type, String name, Map<String, Object> config) {
        Map<String, Object> n = new LinkedHashMap<>();
        n.put("id", id);
        n.put("type", type);
        n.put("name", name);
        n.put("config", config);
        return n;
    }

    /** 校验并返回规范化后的工作流 JSON；不合法时抛出业务异常 */
    static String validateGraph(String graphJson) {
        JsonNode root;
        try {
            root = MAPPER.readTree(graphJson == null || graphJson.isBlank() ? "{}" : graphJson);
        } catch (Exception e) {
            throw new ServiceException("[AI_WF_007] 工作流 JSON 不是合法格式");
        }
        if (!root.path("graph").isMissingNode() && root.path("nodes").isMissingNode()) {
            root = root.path("graph");
        }
        JsonNode nodesNode = root.path("nodes");
        if (!nodesNode.isArray() || nodesNode.isEmpty()) {
            throw new ServiceException("[AI_WF_008] 工作流至少需要一个节点");
        }
        if (nodesNode.size() > MAX_NODES) {
            throw new ServiceException("[AI_WF_009] 节点数量不能超过 " + MAX_NODES + " 个");
        }
        Set<String> ids = new HashSet<>();
        boolean hasStart = false;
        for (JsonNode n : nodesNode) {
            String id = n.path("id").asText("").trim();
            if (id.isEmpty()) {
                throw new ServiceException("[AI_WF_010] 存在缺少 id 的节点");
            }
            if (!ids.add(id)) {
                throw new ServiceException("[AI_WF_011] 节点 id 重复：" + id);
            }
            String type = n.path("type").asText("").toUpperCase();
            if (!NODE_TYPES.contains(type)) {
                throw new ServiceException("[AI_WF_012] 不支持的节点类型：" + type);
            }
            if ("START".equals(type)) {
                hasStart = true;
            }
        }
        if (!hasStart) {
            throw new ServiceException("[AI_WF_013] 工作流缺少开始节点(START)");
        }
        AiWorkflowGraph graph = AiWorkflowGraph.parse(root);
        int edgeCount = 0;
        for (JsonNode n : nodesNode) {
            String id = n.path("id").asText("").trim();
            String type = n.path("type").asText("").toUpperCase();
            JsonNode config = n.path("config");
            List<AiWorkflowGraph.Edge> out = graph.out(id);
            edgeCount += out.size();
            if ("END".equals(type) && !out.isEmpty()) {
                throw new ServiceException("[AI_WF_014] 结束节点不能连接后续节点");
            }
            if ("CONDITION".equals(type) || "INTENT".equals(type)) {
                if (out.isEmpty()) {
                    throw new ServiceException("[AI_WF_014] 分支节点至少需要配置一个分支");
                }
                if (out.size() > AiWorkflowGraph.maxAdjacent()) {
                    throw new ServiceException("[AI_WF_021] 条件节点分支数量不能超过 " + AiWorkflowGraph.maxAdjacent() + " 个");
                }
                long defaults = out.stream().filter(AiWorkflowGraph.Edge::isDefault).count();
                if (defaults > 1) {
                    throw new ServiceException("[AI_WF_022] 条件节点只能设置一个默认分支");
                }
                for (AiWorkflowGraph.Edge edge : out) {
                    if (!ids.contains(edge.target())) {
                        throw new ServiceException("[AI_WF_015] 条件分支指向不存在的节点：" + edge.target());
                    }
                    if (id.equals(edge.target())) {
                        throw new ServiceException("[AI_WF_023] 节点不能连接自身：" + id);
                    }
                    if (!edge.isDefault() && (edge.condition() == null || edge.condition().isBlank())) {
                        throw new ServiceException("[AI_WF_024] 条件分支必须填写判断表达式，或将其中一条设为默认分支");
                    }
                }
            } else if (!"END".equals(type)) {
                if (out.size() > AiWorkflowGraph.maxAdjacent()) {
                    throw new ServiceException("[AI_WF_021] 节点出边数量不能超过 " + AiWorkflowGraph.maxAdjacent() + " 个");
                }
                Set<String> targets = new HashSet<>();
                for (AiWorkflowGraph.Edge edge : out) {
                    if (!ids.contains(edge.target())) {
                        throw new ServiceException("[AI_WF_015] 节点 " + id + " 的下一节点不存在：" + edge.target());
                    }
                    if (id.equals(edge.target())) {
                        throw new ServiceException("[AI_WF_023] 节点不能连接自身：" + id);
                    }
                    if (!targets.add(edge.target())) {
                        throw new ServiceException("[AI_WF_025] 节点 " + id + " 存在重复连线：" + edge.target());
                    }
                }
                if ("APPROVAL".equals(type) && out.size() > 1) {
                    throw new ServiceException("[AI_WF_026] 人工确认节点暂不支持多路分支");
                }
            }
            if ("LLM".equals(type) && config.path("prompt").asText("").isBlank()) {
                throw new ServiceException("[AI_WF_016] 大模型节点必须填写提示词");
            }
            if ("TOOL".equals(type) && config.path("code").asText("").isBlank()) {
                throw new ServiceException("[AI_WF_017] 工具节点必须选择工具");
            }
            if ("ASSIGN".equals(type) && config.path("name").asText("").isBlank()) {
                throw new ServiceException("[AI_WF_019] 变量赋值节点必须填写变量名");
            }
            if ("APPROVAL".equals(type) && config.path("title").asText("").isBlank()) {
                throw new ServiceException("[AI_WF_020] 人工确认节点必须填写确认标题");
            }
            if ("ANSWER".equals(type) && config.path("template").asText("").isBlank()) {
                throw new ServiceException("[AI_WF_018] 回复节点必须填写输出模板");
            }
        }
        if (edgeCount > 80) {
            throw new ServiceException("[AI_WF_027] 工作流连线数量不能超过 80 条");
        }
        try {
            return MAPPER.writeValueAsString(root);
        } catch (Exception e) {
            throw new ServiceException("[AI_WF_007] 工作流 JSON 序列化失败");
        }
    }

    private Workflow require(String tenant, Long id) {
        Workflow w = contentRepo.findWorkflow(tenant, id);
        if (w == null) {
            throw new ServiceException("[AI_WF_003] 工作流不存在或已删除");
        }
        return w;
    }

    static Map<String, Object> stepView(AiModels.RunStep s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seq", s.seq());
        m.put("stepType", s.stepType());
        m.put("name", s.name());
        m.put("status", s.status());
        m.put("input", s.inputText());
        m.put("output", s.outputText());
        m.put("durationMs", s.durationMs());
        m.put("error", s.errorMessage());
        return m;
    }

    static Map<String, Object> versionView(WorkflowVersion v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(v.id()));
        m.put("workflowId", String.valueOf(v.workflowId()));
        m.put("versionNo", v.versionNo());
        m.put("modelId", v.modelId() == null ? null : String.valueOf(v.modelId()));
        m.put("publishNote", v.publishNote());
        m.put("createTime", v.createTime());
        return m;
    }

    static Map<String, Object> view(Workflow w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(w.id()));
        m.put("name", w.name());
        m.put("description", w.description());
        m.put("modelId", w.modelId() == null ? null : String.valueOf(w.modelId()));
        Map<String, Object> graph = AiJson.map(w.graphJson());
        m.put("graph", graph);
        m.put("nodeCount", graph.get("nodes") instanceof List<?> l ? l.size() : 0);
        m.put("status", w.status());
        m.put("version", w.version());
        m.put("publishedVersionId", w.publishedVersionId() == null ? null : String.valueOf(w.publishedVersionId()));
        m.put("updateTime", w.updateTime());
        return m;
    }
}