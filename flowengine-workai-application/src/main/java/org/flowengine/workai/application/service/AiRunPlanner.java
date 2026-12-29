package org.flowengine.workai.application.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.application.support.AiChainSupport;
import org.flowengine.workai.application.support.AiRunFailure;
import org.flowengine.workai.application.support.AiRunSchemaValidator;
import org.flowengine.workai.application.support.AiRunSpecCatalog;
import org.flowengine.workai.application.support.AiRunSpecCatalog.ActionSpec;
import org.flowengine.workai.application.support.AiRunSpecCatalog.AgentManifest;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamOptions;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Agent Runtime Planner（§8.3）：
 * - auto/demo：确定性规则规划器（与前端 workflow-deterministic-rule-v1 同口径的关键词/实体抽取，
 *   只在 Agent Manifest 允许且 agent_allowed=true、risk&lt;=max_risk、非 L4 的动作中选择）；
 * - model：调用已配置模型输出严格 JSON 数组，允许 1 次带错误提示的修复重试；
 *   未配置模型 AI_MODEL_UNAVAILABLE（503），超时 AI_MODEL_TIMEOUT（504），不得静默回退。
 */
@Component
public class AiRunPlanner {

    public static final String DETERMINISTIC_PLANNER_ID = "workflow-deterministic-rule-v1";
    public static final String LLM_PLANNER_ID = "llm-plan-v1";
    public static final String PROMPT_VERSION = "workflow-copilot-plan-v1";

    private final AiRunSpecCatalog catalog;
    private final AiLlmGateway gateway;
    private final AiWorkflowEngine workflowEngine;
    private final ObjectMapper mapper = new ObjectMapper();
    private static final ObjectMapper STATIC_MAPPER = new ObjectMapper();

    public AiRunPlanner(AiRunSpecCatalog catalog, AiLlmGateway gateway, AiWorkflowEngine workflowEngine) {
        this.catalog = catalog;
        this.gateway = gateway;
        this.workflowEngine = workflowEngine;
    }

    /** 计划结果（元数据供 RunView.meta / fe_ai_run.meta_json 落库）。 */
    public record PlanResult(List<Map<String, Object>> plan, String planner, String provider, String model,
                             String promptVersion, boolean repairedPlan, int promptTokens, int completionTokens,
                             Map<String, Object> llmMeta) {

        /** 向后兼容构造（无 hybrid/降级元数据）。 */
        public PlanResult(List<Map<String, Object>> plan, String planner, String provider, String model,
                          String promptVersion, boolean repairedPlan, int promptTokens, int completionTokens) {
            this(plan, planner, provider, model, promptVersion, repairedPlan, promptTokens, completionTokens, null);
        }
    }

    /** LLM advisory（抽取建议/评审意见）结果：payload 为写入 result 的独立字段，tokens 供预算累计。 */
    public record AdvisoryResult(Map<String, Object> payload, int promptTokens, int completionTokens,
                                 String model, String provider) {
    }

    /** 该 Agent 当前可用（进入工具列表）的动作集合：allowed ∩ 非 denied ∩ agent_allowed ∩ risk&lt;=max_risk ∩ 非 L4。 */
    public List<ActionSpec> allowedSpecs(AgentManifest manifest) {
        List<ActionSpec> out = new ArrayList<>();
        if (manifest == null) {
            return out;
        }
        Set<String> denied = new LinkedHashSet<>(manifest.deniedActions());
        int maxRank = AiRunSpecCatalog.riskRank(manifest.maxRisk());
        for (String code : manifest.allowedActions()) {
            if (denied.contains(code)) {
                continue;
            }
            ActionSpec spec = catalog.action(code);
            if (spec == null || !spec.agentAllowed()) {
                continue;
            }
            int rank = AiRunSpecCatalog.riskRank(spec.risk());
            if (rank >= 4 || rank > maxRank) {
                continue;
            }
            out.add(spec);
        }
        return out;
    }

    /** 动作是否被该 Agent 允许调用（用于校验模型输出；不允许抛 AI_TOOL_NOT_ALLOWED）。 */
    public void assertAllowed(String actionCode, AgentManifest manifest, List<ActionSpec> allowedSpecs) {
        ActionSpec spec = catalog.action(actionCode);
        if (spec == null) {
            return;
        }
        boolean inAllowed = allowedSpecs.stream().anyMatch(a -> a.code().equals(actionCode));
        if (!inAllowed || manifest.deniedActions().contains(actionCode) || !spec.agentAllowed()
                || AiRunSpecCatalog.riskRank(spec.risk()) >= 4) {
            throw new AiRunFailure("AI_TOOL_NOT_ALLOWED",
                    "动作不在当前 Agent 允许范围（白名单/风险等级/denied 校验失败）：" + actionCode, 403, false);
        }
    }

    /**
     * 生成计划。
     *
     * @param mode      auto / model / demo（auto 在未配置模型时走确定性规则，不假装成模型）
     * @param context   请求 context（仅路由/对象提示，不信任 role）
     * @param deadlineMs 本次 run 的预算截止时间戳（毫秒），用于模型调用超时
     */
    public PlanResult plan(String tenantId, String mode, String prompt, Map<String, Object> context,
                           AgentManifest manifest) {
        List<ActionSpec> allowed = allowedSpecs(manifest);
        if ("model".equals(mode)) {
            return planWithModel(tenantId, prompt, context, manifest, allowed);
        }
        if ("hybrid".equals(mode)) {
            return planHybrid(tenantId, prompt, context, manifest, allowed);
        }
        List<Map<String, Object>> plan = deterministicPlan(prompt, context, allowed);
        return new PlanResult(plan, DETERMINISTIC_PLANNER_ID, null, null, PROMPT_VERSION, false, 0, 0);
    }

    /**
     * hybrid（PLAN §1.2）：有可用模型先模型规划 → 走与 auto 相同的确定性校验（能力/白名单/风险/Schema/
     * 步数/链引用）→ 通过即用；模型不可用/超时/输出非法（含校验失败）降级确定性规划，
     * 并在 {@link PlanResult#llmMeta()} 写 llmDegraded/llmError/requestedMode；未配置模型时
     * llmDegraded=false、llmSkipped=AI_MODEL_UNAVAILABLE，不假装模型参与。预算类错误不降级（直接抛出）。
     */
    private PlanResult planHybrid(String tenantId, String prompt, Map<String, Object> context,
                                 AgentManifest manifest, List<ActionSpec> allowed) {
        Map<String, Object> llmMeta = new LinkedHashMap<>();
        llmMeta.put("requestedMode", "hybrid");
        ModelConnection conn;
        try {
            conn = workflowEngine.resolveConn(tenantId, null);
        } catch (RuntimeException e) {
            conn = null;
        }
        if (conn == null) {
            PlanResult deterministic = deterministicResult(prompt, context, allowed);
            llmMeta.put("llmDegraded", false);
            llmMeta.put("llmSkipped", "AI_MODEL_UNAVAILABLE");
            return withLlmMeta(deterministic, llmMeta);
        }
        try {
            PlanResult modelPlan = planWithModel(tenantId, prompt, context, manifest, allowed);
            // 与 auto 相同的确定性校验：模型输出必须通过全部规则才可执行
            validateExecutable(modelPlan.plan(), manifest);
            llmMeta.put("llmDegraded", false);
            llmMeta.put("llmUsed", true);
            llmMeta.put("llmModel", modelPlan.model());
            return withLlmMeta(modelPlan, llmMeta);
        } catch (AiRunFailure f) {
            if (!isDegradableModelFailure(f.code())) {
                throw f;
            }
            PlanResult deterministic = deterministicResult(prompt, context, allowed);
            llmMeta.put("llmDegraded", true);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("code", degradableCode(f.code()));
            error.put("message", truncate(safeMsg(f), 300));
            llmMeta.put("llmError", error);
            return withLlmMeta(deterministic, llmMeta);
        }
    }

    private static boolean isDegradableModelFailure(String code) {
        return "AI_MODEL_UNAVAILABLE".equals(code) || "AI_MODEL_TIMEOUT".equals(code)
                || "AI_PLAN_INVALID".equals(code) || "AI_TOOL_NOT_ALLOWED".equals(code)
                || "AI_MODEL_OUTPUT_INVALID".equals(code);
    }

    /** 契约 §1.2 限定 llmError.code ∈ {UNAVAILABLE,TIMEOUT,AI_PLAN_INVALID}，白名单拒绝归一为计划非法。 */
    private static String degradableCode(String code) {
        if ("AI_MODEL_UNAVAILABLE".equals(code) || "AI_MODEL_TIMEOUT".equals(code)) {
            return code;
        }
        return "AI_PLAN_INVALID";
    }

    private PlanResult deterministicResult(String prompt, Map<String, Object> context, List<ActionSpec> allowed) {
        List<Map<String, Object>> plan = deterministicPlan(prompt, context, allowed);
        return new PlanResult(plan, DETERMINISTIC_PLANNER_ID, null, null, PROMPT_VERSION, false, 0, 0);
    }

    private static PlanResult withLlmMeta(PlanResult base, Map<String, Object> llmMeta) {
        return new PlanResult(base.plan(), base.planner(), base.provider(), base.model(), base.promptVersion(),
                base.repairedPlan(), base.promptTokens(), base.completionTokens(), llmMeta);
    }

    /**
     * 计划发布前的统一确定性校验（AppService 与 hybrid 共用，保证模型/确定性计划同一把尺子）：
     * 步数上限、能力已登记、Agent 白名单/风险、输入 Schema、链式引用（dependsOn/占位符前向/环）。
     */
    public void validateExecutable(List<Map<String, Object>> plan, AgentManifest manifest) {
        if (plan == null) {
            return;
        }
        List<ActionSpec> allowed = allowedSpecs(manifest);
        if (plan.size() > manifest.maxSteps()) {
            throw new AiRunFailure("AI_PLAN_INVALID",
                    "计划步骤数 " + plan.size() + " 超过上限 max_steps=" + manifest.maxSteps(), 422, true);
        }
        for (Map<String, Object> step : plan) {
            String stepId = String.valueOf(step.getOrDefault("stepId", ""));
            String cap = String.valueOf(step.getOrDefault("capabilityId", ""));
            ActionSpec spec = catalog.action(cap);
            if (spec == null) {
                throw new AiRunFailure("AI_PLAN_INVALID",
                        "计划步骤 " + stepId + " 引用了未注册能力：" + cap, 422, true);
            }
            assertAllowed(cap, manifest, allowed);
            @SuppressWarnings("unchecked")
            Map<String, Object> args = step.get("args") instanceof Map<?, ?> m
                    ? (Map<String, Object>) m : Map.of();
            String err = AiRunSchemaValidator.validate(catalog.inputSchema(spec), args);
            if (err != null) {
                throw new AiRunFailure("AI_PLAN_INVALID",
                        "计划步骤 " + stepId + " 参数不符合输入 Schema：" + err, 422, true);
            }
        }
        AiChainSupport.validatePlan(plan);
    }

    // ==================== 确定性规则规划器 ====================

    private static final Map<String, String[]> KEYWORDS = new LinkedHashMap<>();

    static {
        KEYWORDS.put("workflow.todo.list", new String[]{"查看我的待办", "我的待办", "待办列表", "待办任务", "待我办理", "todo list"});
        KEYWORDS.put("workflow.done.list", new String[]{"查看我已办流程", "我的已办", "我已办", "已办流程", "已办任务", "done list"});
        KEYWORDS.put("workflow.initiated.list", new String[]{"查看我发起的流程", "我发起的流程", "我发起的", "发起记录", "我的申请流程", "initiated list"});
        KEYWORDS.put("workflow.inst.detail", new String[]{"查看流程详情", "流程详情", "实例详情", "审批记录", "流程进度", "inst detail"});
        KEYWORDS.put("workflow.instance.start", new String[]{"发起流程", "新建流程", "提交申请", "发起申请", "start instance"});
        KEYWORDS.put("workflow.ai.step", new String[]{"ai 步骤委派", "流程 ai 步骤", "委派 agent 任务", "工作流 ai 步骤", "ai step"});
        KEYWORDS.put("d30101.save", new String[]{"保存流程模型", "保存模型", "模型草案保存", "d30101.save"});
        KEYWORDS.put("d30102.start", new String[]{"d30102.start", "d30102 启动", "启动流程运行实例", "启动运行实例"});
        KEYWORDS.put("d30103.save", new String[]{"保存编排方案", "保存 ai 编排", "ai 编排草案", "d30103.save"});
        // W5 流程超级智能化：5 个只读能力（仅在 Manifest 允许且 spec 已登记时才会进入候选）
        KEYWORDS.put("workflow.form.prefill", new String[]{"智能发起预填", "智能发起", "表单预填", "帮我预填", "预填",
                "帮我填单", "帮我填写", "智能填单", "填单", "prefill"});
        KEYWORDS.put("workflow.precheck", new String[]{"流程预审", "预审", "帮我检查这单", "帮我检查", "有没有风险",
                "提交前检查", "风险检查", "预检", "precheck"});
        KEYWORDS.put("workflow.task.brief", new String[]{"审批摘要", "这单要不要批", "怎么建议", "审批建议", "任务摘要",
                "待办摘要", "审批一页纸", "帮我看看这个任务", "task brief",
                // WFCP-205/206 原句信号（206 无 taskId 也应命中 brief，缺参由后续澄清/空壳处理）
                "审批要点", "风险点", "摘要和风险", "审批任务的摘要", "任务的摘要",
                "总结待办任务", "审批要点、风险点和建议", "审批风险"});
        KEYWORDS.put("workflow.route.evaluate", new String[]{"路由预演", "路由评估", "风险动态路由", "会走哪些审批人",
                "审批路由", "风险等级", "走什么审批", "审批节点", "route evaluate",
                // WFCP-207/208 原句信号
                "走什么路由", "该走什么路由", "什么路由", "审批路径", "走哪些审批人", "路由怎么走"});
        KEYWORDS.put("workflow.post.status", new String[]{"审批后执行台账", "执行台账", "审批后执行情况", "审批后执行",
                "下游执行记录", "执行情况", "post status"});
    }

    private List<Map<String, Object>> deterministicPlan(String prompt, Map<String, Object> context,
                                                        List<ActionSpec> allowed) {
        String raw = prompt == null ? "" : prompt.trim();
        if (raw.isEmpty() || allowed.isEmpty()) {
            return List.of();
        }
        String text = normalize(raw);
        // PLAN §1.1.5：同时表达「待办挑一条/最紧急/第一条」+「预审」+「审批摘要」时输出 4 步链。
        List<Map<String, Object>> chain = chainPlanIfMatched(raw, context, allowed);
        if (chain != null) {
            return chain;
        }
        ActionSpec best = null;
        int bestScore = 0;
        int bestLen = -1;
        for (ActionSpec spec : allowed) {
            List<String> candidates = new ArrayList<>();
            candidates.add(spec.code());
            candidates.add(spec.displayName());
            String[] kws = KEYWORDS.getOrDefault(spec.code(), new String[0]);
            candidates.addAll(List.of(kws));
            int specBase = 0;
            int specLen = -1;
            for (String c : candidates) {
                String value = normalize(c);
                if (value.isEmpty()) {
                    continue;
                }
                int score = 0;
                if (value.equals(text)) {
                    score = 3;
                } else if (text.contains(value)) {
                    score = 2;
                }
                if (score > specBase || (score == specBase && value.length() > specLen)) {
                    specBase = score;
                    specLen = value.length();
                }
            }
            if (specBase == 0) {
                continue;
            }
            // 特异性/槽位权重：解决泛词劫持（如“待办任务”劫持 task.brief、“预审”劫持 route.evaluate）。
            int score = specBase + specificityBonus(spec.code(), text);
            boolean better = best == null || score > bestScore
                    || (score == bestScore && specLen > bestLen);
            if (better) {
                best = spec;
                bestScore = score;
                bestLen = specLen;
            }
        }
        if (best == null) {
            return List.of();
        }
        Map<String, Object> args = extractArgs(best.code(), raw, context);
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("stepId", "s1");
        step.put("capabilityId", best.code());
        step.put("args", args);
        step.put("reason", "确定性规则匹配：用户请求「" + truncate(raw, 60) + "」命中已登记能力 " + best.code()
                + "（" + best.displayName() + "）");
        List<Map<String, Object>> plan = new ArrayList<>();
        plan.add(step);
        return plan;
    }

    // ==================== PLAN §1.1.5 确定性链式模板（todo.list → inst.detail → precheck → task.brief） ====================

    private static final String CHAIN_TODO = "workflow.todo.list";
    private static final String CHAIN_DETAIL = "workflow.inst.detail";
    private static final String CHAIN_PRECHECK = "workflow.precheck";
    private static final String CHAIN_BRIEF = "workflow.task.brief";

    /**
     * 命中链式意图时返回 4 步计划；否则返回 null 走单步匹配。
     * 占位符路径严格对照 spec/schema/action/*.output.json：
     * - todo.list.output.json: todos[].taskId / todos[].instId（hex，供 inst.detail）；
     *   todos[].processInstanceId 为引擎数字号，语义不同，不得传给 inst.detail；
     * - inst.detail.output.json: instance.instId；
     * - precheck.input.json: 无顶层 instanceId（additionalProperties=false），实例引用放入自由对象 formData；
     * - task.brief.input.json: taskId（必填 string）。
     */
    private List<Map<String, Object>> chainPlanIfMatched(String raw, Map<String, Object> context,
                                                          List<ActionSpec> allowed) {
        Set<String> codes = new HashSet<>();
        for (ActionSpec spec : allowed) {
            codes.add(spec.code());
        }
        if (!codes.contains(CHAIN_TODO) || !codes.contains(CHAIN_DETAIL)
                || !codes.contains(CHAIN_PRECHECK) || !codes.contains(CHAIN_BRIEF)) {
            return null;
        }
        boolean todoPick = raw.contains("待办") && containsAny(raw,
                "挑一条", "挑个", "选一条", "选个", "最紧急", "第一条", "第一个", "优先", "任意一条", "随便一条");
        boolean precheckIntent = containsAny(raw, "预审", "预检", "提交前检查", "风险检查");
        boolean briefIntent = containsAny(raw, "审批摘要", "摘要", "审批要点", "审批建议", "任务摘要",
                "审批意见", "审批风险", "brief");
        if (!(todoPick && precheckIntent && briefIntent)) {
            return null;
        }
        List<Map<String, Object>> plan = new ArrayList<>();

        Map<String, Object> s1Args = new LinkedHashMap<>();
        Integer limit = extractLimit(raw, 30);
        s1Args.put("limit", limit != null ? limit : 5);
        plan.add(chainStep("s1", CHAIN_TODO, s1Args,
                "链式规划①：从我的待办中挑选一条（最紧急/第一条）任务", null));

        Map<String, Object> s2Args = new LinkedHashMap<>();
        // 路径与 E 包参考链同构（事件 result.data 根，bracket 下标）；解析器同时兼容不带 data. 前缀与 .0 写法。
        // D1b：inst.detail 要 fe_wf_inst_info.inst_id（32 位 hex），必须取 todos[].instId；
        // todos[].processInstanceId 是 fe_wf_task.proc_inst_id 引擎数字号（如 112525），传过去会 422。
        s2Args.put("instId", "{{steps.s1.data.todos[0].instId}}");
        plan.add(chainStep("s2", CHAIN_DETAIL, s2Args,
                "链式规划②：读取选中待办对应的流程实例详情（instId 来自 s1）", List.of("s1")));

        Map<String, Object> s3Args = extractArgs(CHAIN_PRECHECK, raw, context);
        if (s3Args == null) {
            s3Args = new LinkedHashMap<>();
        }
        // precheck.input.json 顶层无 instanceId（additionalProperties=false，A 包独占 spec），
        // 实例/任务上下文按 E 参考链透传到自由对象 formData（additionalProperties=true）。
        Map<String, Object> formData = new LinkedHashMap<>();
        // D1b：formData 中实例引用同样使用 hex instId（s1 回填值；s2 详情返回后再以 s2.instance.instId 兜底透传）。
        formData.put("instanceId", "{{steps.s1.data.todos[0].instId}}");
        formData.put("taskId", "{{steps.s1.data.todos[0].taskId}}");
        formData.put("instId", "{{steps.s2.data.instance.instId}}");
        s3Args.put("formData", formData);
        plan.add(chainStep("s3", CHAIN_PRECHECK, s3Args,
                "链式规划③：基于选中任务与实例做确定性预审（规则结论，模型不参与判定）", List.of("s1", "s2")));

        Map<String, Object> s4Args = new LinkedHashMap<>();
        // todo.list.output.json: data.todos[].taskId → task.brief.input.json: taskId（必填 string）
        s4Args.put("taskId", "{{steps.s1.data.todos[0].taskId}}");
        plan.add(chainStep("s4", CHAIN_BRIEF, s4Args,
                "链式规划④：生成该待办的审批摘要与风险建议（AI 建议不改变规则结论）", List.of("s1")));
        return plan;
    }

    private static Map<String, Object> chainStep(String stepId, String capabilityId, Map<String, Object> args,
                                                  String reason, List<String> dependsOn) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("stepId", stepId);
        step.put("capabilityId", capabilityId);
        step.put("args", args);
        step.put("reason", reason);
        if (dependsOn != null && !dependsOn.isEmpty()) {
            step.put("dependsOn", dependsOn);
        }
        return step;
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /** taskId 形态：task-20261229-001 / TASK-123 / taskId=...（归一化文本上匹配）。 */
    private static final Pattern TASK_ID_TOKEN =
            Pattern.compile("(?i)\\btask[-_][a-z0-9_.:-]+|taskid\\s*[:：=]?\\s*[a-z0-9_.:-]+");

    /** 路由评估槽位信号：风险分/驳回率/金额/百分比/跨组织/紧急。 */
    private static final Pattern ROUTE_SLOT_SIGNAL = Pattern.compile(
            "风险分|风险评分|驳回率|金额|\\d+(?:\\.\\d+)?\\s*(?:元|块|%|万|w|k)|跨组织|紧急|crossorg|urgent");

    /**
     * 特异性权重：在基础关键词命中分（精确 3 / 包含 2）之上，对强信号共现加分，
     * 保证“taskId + 审批要点/风险/摘要”优先 brief、“路由词 + 评估槽位”优先 route，
     * 同时不改变旧动作泛词（待办任务/流程预审等）在原句中的命中。
     */
    private static int specificityBonus(String code, String text) {
        if ("workflow.task.brief".equals(code)) {
            int bonus = 0;
            boolean hasTaskId = TASK_ID_TOKEN.matcher(text).find();
            boolean briefSignal = containsAny(text, "审批要点", "风险点", "摘要", "要点", "建议", "审批风险");
            if (hasTaskId && briefSignal) {
                bonus += 3;
            }
            if (containsAny(text, "审批要点", "风险点和建议", "摘要和风险", "审批任务的摘要", "任务的摘要",
                    "总结待办任务", "审批摘要", "任务摘要", "待办摘要")) {
                bonus += 2;
            }
            if (text.contains("任务") && containsAny(text, "摘要", "要点", "风险", "建议")) {
                bonus += 1;
            }
            return bonus;
        }
        if ("workflow.route.evaluate".equals(code)) {
            int bonus = 0;
            boolean routeWord = containsAny(text, "路由", "审批路径", "审批人");
            if (routeWord && ROUTE_SLOT_SIGNAL.matcher(text).find()) {
                bonus += 3;
            }
            if (containsAny(text, "走什么路由", "什么路由", "审批路径", "审批路由", "路由评估", "路由预演",
                    "风险动态路由", "会走哪些审批人", "走哪些审批人")) {
                bonus += 2;
            }
            return bonus;
        }
        return 0;
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 布尔标志抽取（crossOrg/urgent 等）：
     * 1) 显式 key=true/false 优先（含 crossOrg:false）；
     * 2) 中文正向词前 1–2 字出现 不/非/未/无/勿/别/无需/不需 时按否定处理（“非常”除外）；
     * 3) 正向词后紧跟“一般/普通/较低/不高”等程度降级词时不置 true（返回 null，保持缺省）。
     * 返回 null 表示未识别（不产出该参数）。
     */
    private static Boolean extractBooleanFlag(String prompt, String key, String[] positiveWords,
                                              String[] downgradeWords) {
        Matcher explicit = Pattern.compile(
                "(?i)\\b" + Pattern.quote(key) + "\\s*[:：=]?\\s*(true|false)\\b").matcher(prompt);
        if (explicit.find()) {
            return Boolean.parseBoolean(explicit.group(1));
        }
        for (String word : positiveWords) {
            Matcher m = Pattern.compile(Pattern.quote(word)).matcher(prompt);
            while (m.find()) {
                if (isNegatedBefore(prompt, m.start())) {
                    return false;
                }
                if (downgradeWords != null && downgradeWords.length > 0
                        && isDowngradedAfter(prompt, m.end(), downgradeWords)) {
                    return null;
                }
                return true;
            }
        }
        return null;
    }

    private static boolean isNegatedBefore(String prompt, int start) {
        int from = Math.max(0, start - 2);
        String prefix = prompt.substring(from, start);
        // “非常紧急”中的“非”不是否定词
        if (prefix.endsWith("非常")) {
            return false;
        }
        return Pattern.compile("(?:无需|不需|不|非|未|无|勿|别)\\s*$").matcher(prefix).find();
    }

    private static boolean isDowngradedAfter(String prompt, int end, String[] downgradeWords) {
        String tail = prompt.substring(end, Math.min(prompt.length(), end + 6));
        for (String word : downgradeWords) {
            if (tail.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Object> extractArgs(String code, String prompt, Map<String, Object> context) {
        Map<String, Object> args = new LinkedHashMap<>();
        Map<String, Object> ref = context == null ? null : asMap(context.get("objectRef"));
        switch (code) {
            case "workflow.todo.list", "workflow.done.list", "workflow.initiated.list" -> {
                Integer limit = extractLimit(prompt);
                if (limit != null) {
                    args.put("limit", limit);
                }
            }
            case "workflow.inst.detail" -> {
                String instId = extractDetailInstId(prompt, ref);
                if (instId != null) {
                    args.put("instId", instId);
                }
            }
            case "workflow.instance.start" -> extractStartArgs(prompt, args);
            case "workflow.ai.step" -> extractAiStepArgs(prompt, args);
            case "d30101.save" -> {
                String json = extractJsonString(prompt);
                if (json != null) {
                    args.put("modelJson", json);
                }
                if (Pattern.compile("aiOriginated", Pattern.CASE_INSENSITIVE).matcher(prompt).find()) {
                    args.put("aiOriginated", true);
                }
            }
            case "d30102.start" -> {
                putIfPresent(args, "instanceKey", group(prompt, "(?i)instanceKey\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)"));
                putIfPresent(args, "modelKey", group(prompt, "(?i)modelKey\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)"));
                String assignee = group(prompt, "(?i)(?:assignee|办理人|指派)\\s*[:：=]?\\s*(\\d+)");
                if (assignee != null) {
                    try {
                        args.put("assignee", Long.parseLong(assignee));
                    } catch (NumberFormatException ignore) {
                        // 非法数字由 Schema 校验拒绝
                    }
                }
                putIfPresent(args, "title", group(prompt, "标题\\s*[:：]\\s*([^\\n]+)"));
            }
            case "d30103.save" -> {
                String bizKey = group(prompt, "(?i)bizKey\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
                if (bizKey == null) {
                    bizKey = group(prompt, "业务\\s*(?:Key|key|键)\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
                }
                putIfPresent(args, "bizKey", bizKey);
                putIfPresent(args, "payloadJson", extractJsonString(prompt));
                if (Pattern.compile("aiOriginated", Pattern.CASE_INSENSITIVE).matcher(prompt).find()) {
                    args.put("aiOriginated", true);
                }
            }
            // ---------------- W5 流程超级智能化 READ 抽取 ----------------
            case "workflow.form.prefill" -> {
                // text 必填，来自用户原始输入全文，不截断、不编造
                args.put("text", prompt);
                putIfPresent(args, "formKey", extractFormKey(prompt));
                Integer prefillLimit = extractLimit(prompt, 20);
                if (prefillLimit != null) {
                    args.put("limit", prefillLimit);
                }
            }
            case "workflow.precheck" -> {
                putIfPresent(args, "formKey", extractFormKey(prompt));
                Double amount = extractAmount(prompt);
                if (amount != null) {
                    args.put("amount", amount);
                }
                String title = group(prompt, "(?i)title\\s*[:：=]?\\s*([^\\s,，;；]+)");
                if (title == null) {
                    title = group(prompt, "标题\\s*[:：=]?\\s*([^\\n,，;；]+)");
                }
                putIfPresent(args, "title", title);
            }
            case "workflow.task.brief" -> putIfPresent(args, "taskId", extractTaskId(prompt, ref));
            case "workflow.route.evaluate" -> {
                putIfPresent(args, "formKey", extractFormKey(prompt));
                Double amount = extractAmount(prompt);
                if (amount != null) {
                    args.put("amount", amount);
                }
                Integer riskScore = extractRiskScore(prompt);
                if (riskScore != null) {
                    args.put("riskScore", riskScore);
                }
                Double rejectRate = extractHistoryRejectRate(prompt);
                if (rejectRate != null) {
                    args.put("historyRejectRate", rejectRate);
                }
                Boolean crossOrg = extractBooleanFlag(prompt, "crossOrg", new String[]{"跨组织"}, new String[0]);
                if (crossOrg != null) {
                    args.put("crossOrg", crossOrg);
                }
                Boolean urgent = extractBooleanFlag(prompt, "urgent", new String[]{"紧急"},
                        new String[]{"一般", "普通", "较低", "不高"});
                if (urgent != null) {
                    args.put("urgent", urgent);
                }
            }
            case "workflow.post.status" -> {
                putIfPresent(args, "instanceId", extractInstanceId(prompt, ref));
                Integer postLimit = extractLimit(prompt, 50);
                if (postLimit != null) {
                    args.put("limit", postLimit);
                }
            }
            default -> {
                // 其他能力无确定性抽取规则
            }
        }
        return args;
    }

    private void extractStartArgs(String prompt, Map<String, Object> args) {
        String title = extractStartTitle(prompt);
        putIfPresent(args, "title", title);
        putIfPresent(args, "procId", group(prompt, "(?i)procId\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)"));
        putIfPresent(args, "procKey", group(prompt, "(?i)procKey\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)"));
        putIfPresent(args, "businessType", group(prompt, "(?i)businessType\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)"));
        Map<String, Object> variables = extractJsonObject(prompt);
        if (variables != null) {
            args.put("variables", variables);
        }
    }

    private void extractAiStepArgs(String prompt, Map<String, Object> args) {
        String goal = group(prompt, "(?i)goal\\s*[:：=]?\\s*([^\\n]+)");
        if (goal == null) {
            goal = group(prompt, "目标\\s*[:：]\\s*([^\\n]+)");
        }
        if (goal == null) {
            goal = extractAfterKeyword(prompt, List.of("ai 步骤委派", "流程 ai 步骤", "委派 agent 任务", "工作流 ai 步骤"),
                    "\\s+(?:goal|taskType|inputs|budgets)\\s*[:：=]");
        }
        putIfPresent(args, "goal", goal);
        putIfPresent(args, "taskType", group(prompt, "(?i)taskType\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)"));
    }

    private static String extractStartTitle(String prompt) {
        String stop = "\\s+(?:procId|procKey|title|businessType|variables|标题)\\s*[:：=]";
        String keyed = group(prompt, "标题\\s*[:：]\\s*([\\s\\S]+)");
        if (keyed != null) {
            String rest = keyed.trim();
            Matcher m = Pattern.compile(stop, Pattern.CASE_INSENSITIVE).matcher(rest);
            if (m.find() && m.start() > 0) {
                rest = rest.substring(0, m.start()).trim();
            }
            if (!rest.isEmpty()) {
                return rest.length() > 200 ? rest.substring(0, 200) : rest;
            }
        }
        String after = extractAfterKeyword(prompt, List.of("发起流程", "新建流程", "提交申请", "发起申请"), stop);
        if (after != null && after.length() > 200) {
            return after.substring(0, 200);
        }
        return after;
    }

    private static String extractAfterKeyword(String prompt, List<String> keywords, String stopPattern) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            int idx = lower.indexOf(keyword.toLowerCase(Locale.ROOT));
            if (idx >= 0) {
                String rest = prompt.substring(idx + keyword.length()).replaceFirst("^[\\s:：,，]+", "");
                Matcher m = Pattern.compile(stopPattern, Pattern.CASE_INSENSITIVE).matcher(rest);
                if (m.find() && m.start() > 0) {
                    rest = rest.substring(0, m.start()).trim();
                }
                if (!rest.isEmpty() && rest.length() <= 200 && !rest.matches("(?i)^[a-z]+\\s*[:：=].*")) {
                    return rest;
                }
            }
        }
        return null;
    }

    private static String extractDetailInstId(String prompt, Map<String, Object> ref) {
        String v = group(prompt, "(?i)instId\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
        if (v == null) {
            v = group(prompt, "(?:实例|流程)\\s*(?:ID|id|编号)\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
        }
        if (v == null) {
            v = group(prompt, "查看流程详情\\s*[:：]?\\s*([A-Za-z0-9_.:-]+)");
        }
        if (v == null && ref != null && "workflowInstance".equals(String.valueOf(ref.get("type")))) {
            v = ref.get("id") == null ? null : String.valueOf(ref.get("id"));
        }
        return v;
    }

    private static Integer extractLimit(String prompt) {
        return extractLimit(prompt, 30);
    }

    private static Integer extractLimit(String prompt, int max) {
        String v = group(prompt, "(\\d+)\\s*条");
        if (v == null) {
            v = group(prompt, "(?i)(?:最多|限制|limit)\\s*[:：=]?\\s*(\\d+)");
        }
        if (v == null) {
            return null;
        }
        try {
            int n = Integer.parseInt(v);
            return n >= 1 && n <= max ? n : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 金额上限：超过 1e12 视为异常输入，不产出。 */
    private static final double MAX_AMOUNT = 1_000_000_000_000.0;

    /**
     * 金额抽取：amount=80000、金额 8万、预算 8 万、¥1,200、8w/8k、裸 “8000元/8000块/8000 RMB/8000元整”；
     * 无法识别返回 null（不编造）。负数（-8000元）丢弃且不设值；非有限值/超上限不产出。
     */
    private static Double extractAmount(String prompt) {
        Matcher keyed = Pattern.compile(
                "(?i)(?:amount|金额|预算|费用)\\s*[:：=]?\\s*([0-9][0-9,]*(?:\\.\\d+)?)\\s*"
                        + "(万|w|千|k|元整|元|块|rmb)?").matcher(prompt);
        while (keyed.find()) {
            Double value = parseAmountToken(keyed.group(1), keyed.group(2), prompt, keyed.start(1));
            if (value != null) {
                return value;
            }
        }
        Matcher currency = Pattern.compile("[¥￥]\\s*([0-9][0-9,]*(?:\\.\\d+)?)").matcher(prompt);
        if (currency.find()) {
            Double value = parseAmountToken(currency.group(1), null, prompt, currency.start(1));
            if (value != null) {
                return value;
            }
        }
        Matcher wan = Pattern.compile("(?<!\\d)([0-9]+(?:\\.[0-9]+)?)\\s*(?:万|w)(?![0-9.])").matcher(prompt);
        if (wan.find()) {
            Double value = parseAmountToken(wan.group(1), "万", prompt, wan.start(1));
            if (value != null) {
                return value;
            }
        }
        // 裸货币单位：8000元 / 8000块 / 8000 元 / 8000 RMB / 8000元整；
        // 数字前禁止数字/负号（-8000元 不得抽成正数），单位后排除“号/年/月/日/时/点”日期上下文。
        Matcher bare = Pattern.compile(
                "(?<!\\d)(?<!-)([0-9]+(?:\\.[0-9]+)?)\\s*(?:元整|元|块|rmb)(?!\\s*[号年月日时点])",
                Pattern.CASE_INSENSITIVE).matcher(prompt);
        while (bare.find()) {
            Double value = parseAmountToken(bare.group(1), null, prompt, bare.start(1));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /** 解析并校验单个金额 token；非法/负数/非有限/超上限返回 null。 */
    private static Double parseAmountToken(String rawNumber, String unit, String prompt, int numberStart) {
        if (numberStart > 0) {
            int p = numberStart - 1;
            while (p >= 0 && Character.isWhitespace(prompt.charAt(p))) {
                p--;
            }
            if (p >= 0 && (prompt.charAt(p) == '-' || prompt.charAt(p) == '−')) {
                return null;
            }
        }
        double value;
        try {
            value = Double.parseDouble(rawNumber.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
        if (!Double.isFinite(value) || value < 0 || value > MAX_AMOUNT) {
            return null;
        }
        if (unit != null) {
            String u = unit.toLowerCase(Locale.ROOT);
            if ("万".equals(u) || "w".equals(u)) {
                value *= 10000;
            } else if ("千".equals(u) || "k".equals(u)) {
                value *= 1000;
            }
        }
        if (!Double.isFinite(value) || value < 0 || value > MAX_AMOUNT) {
            return null;
        }
        return Math.round(value * 100) / 100.0;
    }

    private static String extractFormKey(String prompt) {
        return group(prompt, "(?i)formKey\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
    }

    /**
     * 历史驳回率：带 % 一律 /100（0.2%→0.002、20%→0.2）；不带 % 时仅接受 [0,1] 小数
     * （0.2→0.2 保留；1.5、20 等 >1 的裸值视为非法，不做隐式 /100）。
     */
    private static Double extractHistoryRejectRate(String prompt) {
        Matcher m = Pattern.compile(
                "(?i)historyRejectRate\\s*[:：=]?\\s*([0-9]*\\.?[0-9]+)\\s*(%)?").matcher(prompt);
        if (!m.find()) {
            m = Pattern.compile(
                    "历史驳回率\\s*[:：=]?\\s*([0-9]+(?:\\.[0-9]+)?)\\s*(%)?").matcher(prompt);
            if (!m.find()) {
                return null;
            }
        }
        String v = m.group(1);
        boolean percent = m.group(2) != null;
        try {
            double rate = Double.parseDouble(v);
            if (!Double.isFinite(rate) || rate < 0) {
                return null;
            }
            if (percent) {
                rate = rate / 100.0;
            } else if (rate > 1) {
                return null;
            }
            return rate <= 1 ? Math.round(rate * 1000) / 1000.0 : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 风险分：数字边界 {@code (?<!\d)\d{1,3}(?!\d)}，且不接受小数截断
     * （“85.5”整体不匹配，不能抽成 85）；范围 0–100。
     */
    private static Integer extractRiskScore(String prompt) {
        Matcher m = Pattern.compile(
                "(?i)riskScore\\s*[:：=]?\\s*(?<!\\d)(\\d{1,3})(?!\\d)(?!\\s*[.．]\\d)").matcher(prompt);
        if (!m.find()) {
            m = Pattern.compile(
                    "风险(?:分|评分)\\s*[:：=]?\\s*(?<!\\d)(\\d{1,3})(?!\\d)(?!\\s*[.．]\\d)").matcher(prompt);
            if (!m.find()) {
                return null;
            }
        }
        try {
            int n = Integer.parseInt(m.group(1));
            return n >= 0 && n <= 100 ? n : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String extractTaskId(String prompt, Map<String, Object> ref) {
        String v = group(prompt, "(?i)taskId\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
        if (v == null) {
            v = group(prompt, "(?:任务|待办)\\s*(?:ID|id|编号)\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
        }
        if (v == null) {
            v = group(prompt, "(?:任务|待办)\\s+([A-Za-z0-9][A-Za-z0-9_.:-]*)");
        }
        if (v == null) {
            v = group(prompt, "(?i)\\b(TASK[-_][A-Za-z0-9_.:-]+)");
        }
        if (v == null && ref != null && "workflowTask".equals(String.valueOf(ref.get("type")))) {
            v = ref.get("id") == null ? null : String.valueOf(ref.get("id"));
        }
        return v;
    }

    private static String extractInstanceId(String prompt, Map<String, Object> ref) {
        String v = group(prompt, "(?i)instanceId\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
        if (v == null) {
            v = group(prompt, "(?:实例|流程)\\s*(?:ID|id|编号)\\s*[:：=]?\\s*([A-Za-z0-9_.:-]+)");
        }
        if (v == null) {
            v = group(prompt, "实例\\s+([A-Za-z0-9][A-Za-z0-9_.:-]*)");
        }
        if (v == null && ref != null && "workflowInstance".equals(String.valueOf(ref.get("type")))) {
            v = ref.get("id") == null ? null : String.valueOf(ref.get("id"));
        }
        return v;
    }

    private static String extractJsonString(String prompt) {
        int start = prompt.indexOf('{');
        int end = prompt.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        String candidate = prompt.substring(start, end + 1);
        try {
            JsonNode node = new ObjectMapper().readTree(candidate);
            if (node != null && (node.isObject() || node.isArray())) {
                return candidate;
            }
        } catch (Exception ignore) {
            return null;
        }
        return null;
    }

    private Map<String, Object> extractJsonObject(String prompt) {
        String json = extractJsonString(prompt);
        if (json == null || !json.trim().startsWith("{")) {
            return null;
        }
        try {
            return mapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            return null;
        }
    }

    private static String group(String input, String regex) {
        Matcher m = Pattern.compile(regex).matcher(input);
        if (!m.find()) {
            return null;
        }
        String v = m.group(1) == null ? "" : m.group(1).trim();
        return v.isEmpty() ? null : v;
    }

    private static void putIfPresent(Map<String, Object> args, String key, String value) {
        if (value != null && !value.isEmpty()) {
            args.put(key, value);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            return out;
        }
        return null;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    // ==================== 模型规划器 ====================

    private PlanResult planWithModel(String tenantId, String prompt, Map<String, Object> context,
                                     AgentManifest manifest, List<ActionSpec> allowed) {
        ModelConnection conn = workflowEngine.resolveConn(tenantId, null);
        if (conn == null) {
            throw new AiRunFailure("AI_MODEL_UNAVAILABLE",
                    "未配置可用的对话模型，mode=model 无法规划；请先在「模型配置」接入并启用模型", 503, true);
        }
        String provider = conn.provider().provider().code();
        String model = conn.model().modelKey();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(buildPlanSystemPrompt(allowed)));
        StringBuilder user = new StringBuilder(prompt);
        if (context != null && !context.isEmpty()) {
            user.append("\n\n[context]\n").append(AiJson.toJson(context));
        }
        messages.add(ChatMessage.user(user.toString()));

        int promptTokens = 0;
        int completionTokens = 0;
        String content = null;
        boolean repaired = false;
        for (int attempt = 0; attempt < 2; attempt++) {
            AiLlmGateway.StreamResult res;
            try {
                res = gateway.stream(conn, messages, List.of(), 1024, 0.1,
                        new StreamOptions(null, null, 30_000L), null);
            } catch (RuntimeException e) {
                if (isTimeout(e)) {
                    throw new AiRunFailure("AI_MODEL_TIMEOUT", "模型规划调用超时：" + safeMsg(e), 504, true);
                }
                throw new AiRunFailure("AI_MODEL_UNAVAILABLE", "模型规划调用失败：" + safeMsg(e), 503, true);
            }
            if (res != null && res.usage() != null) {
                promptTokens += res.usage().promptTokens();
                completionTokens += res.usage().completionTokens();
            }
            content = res == null || res.content() == null ? "" : res.content();
            if (promptTokens + completionTokens > manifest.maxTokensPerTask()) {
                throw new AiRunFailure("AI_BUDGET_EXCEEDED",
                        "模型规划消耗 token " + (promptTokens + completionTokens) + " 超过预算 max_tokens_per_task="
                                + manifest.maxTokensPerTask(), 429, false);
            }
            ParseOutcome outcome = parsePlan(content, manifest, allowed);
            if (outcome.plan != null) {
                return new PlanResult(outcome.plan, LLM_PLANNER_ID, provider, model, PROMPT_VERSION, repaired,
                        promptTokens, completionTokens);
            }
            if (attempt == 0) {
                repaired = true;
                messages.add(ChatMessage.assistant(content, null, null));
                messages.add(ChatMessage.user("上次输出不合法：" + String.join("；", outcome.errors)
                        + "。请只输出严格的 JSON 数组（[{stepId,capabilityId,args,reason}]），不要 Markdown 代码围栏或额外说明。"));
            } else {
                throw new AiRunFailure("AI_PLAN_INVALID",
                        "模型输出计划不合法：" + String.join("；", outcome.errors), 422, true);
            }
        }
        throw new AiRunFailure("AI_PLAN_INVALID", "模型输出计划不合法", 422, true);
    }

    private String buildPlanSystemPrompt(List<ActionSpec> allowed) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是流程智能助手，只能从下列已登记动作中选择能力规划步骤。\n");
        sb.append("输出必须是严格的 JSON 数组，元素形如 {\"stepId\":\"s1\",\"capabilityId\":\"...\",\"args\":{},\"reason\":\"...\"}，");
        sb.append("禁止 Markdown 代码围栏与任何解释文字；args 必须满足对应动作的 input_schema；最多 ")
                .append(Math.max(1, allowed.size())).append(" 个动作可选。\n可用动作：\n");
        for (ActionSpec spec : allowed) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("capabilityId", spec.code());
            item.put("display_name", spec.displayName());
            item.put("business_definition", spec.businessDefinition());
            item.put("risk", spec.risk());
            item.put("requires_confirmation", spec.requiresConfirmation());
            item.put("input_schema", catalog.inputSchema(spec));
            sb.append("- ").append(AiJson.toJson(item)).append('\n');
        }
        return sb.toString();
    }

    private record ParseOutcome(List<Map<String, Object>> plan, List<String> errors) {
    }

    private ParseOutcome parsePlan(String content, AgentManifest manifest, List<ActionSpec> allowed) {
        List<String> errors = new ArrayList<>();
        String raw = content == null ? "" : content.trim();
        if (raw.isEmpty()) {
            return new ParseOutcome(null, List.of("输出为空"));
        }
        if (raw.startsWith("```") || !raw.startsWith("[")) {
            return new ParseOutcome(null, List.of("计划必须为严格 JSON 数组（禁止代码围栏/自然语言）"));
        }
        JsonNode root;
        try {
            root = mapper.readTree(raw);
        } catch (Exception e) {
            return new ParseOutcome(null, List.of("JSON 解析失败：" + safeMsg(e)));
        }
        if (root == null || !root.isArray()) {
            return new ParseOutcome(null, List.of("计划必须为 JSON 数组"));
        }
        if (root.size() > manifest.maxSteps()) {
            return new ParseOutcome(null, List.of("计划步骤数 " + root.size() + " 超过上限 max_steps="
                    + manifest.maxSteps()));
        }
        List<Map<String, Object>> plan = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (int i = 0; i < root.size(); i++) {
            JsonNode n = root.get(i);
            int idx = i + 1;
            if (n == null || !n.isObject()) {
                errors.add("第 " + idx + " 步必须为 JSON 对象");
                continue;
            }
            String stepId = n.path("stepId").isTextual() ? n.path("stepId").asText().trim() : "";
            String capabilityId = n.path("capabilityId").isTextual() ? n.path("capabilityId").asText().trim() : "";
            JsonNode argsNode = n.path("args");
            String reason = n.path("reason").isTextual() ? n.path("reason").asText().trim() : "";
            if (stepId.isEmpty() || !stepId.matches("^[A-Za-z0-9_-]{1,32}$")) {
                errors.add("第 " + idx + " 步 stepId 缺失或非法");
            } else if (!seen.add(stepId)) {
                errors.add("第 " + idx + " 步 stepId 重复：" + stepId);
            }
            if (capabilityId.isEmpty()) {
                errors.add("第 " + idx + " 步缺少 capabilityId");
            } else {
                ActionSpec spec = catalog.action(capabilityId);
                if (spec == null) {
                    errors.add("第 " + idx + " 步引用了未注册能力：" + capabilityId);
                } else {
                    // 白名单拒绝：直接终止（不进入修复重试）
                    assertAllowed(capabilityId, manifest, allowed);
                }
            }
            if (argsNode == null || !argsNode.isObject()) {
                errors.add("第 " + idx + " 步 args 必须为 JSON 对象");
            }
            if (reason.isEmpty()) {
                errors.add("第 " + idx + " 步缺少 reason");
            }
            if (errors.isEmpty()) {
                Map<String, Object> args = mapper.convertValue(argsNode,
                        new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
                        });
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("stepId", stepId);
                step.put("capabilityId", capabilityId);
                step.put("args", args);
                step.put("reason", reason);
                plan.add(step);
            }
        }
        if (!errors.isEmpty()) {
            return new ParseOutcome(null, errors);
        }
        // 模型生成的链式计划同样校验前向/自引用/环与占位符形态
        try {
            AiChainSupport.validatePlan(plan);
        } catch (AiRunFailure chain) {
            return new ParseOutcome(null, List.of(chain.getMessage()));
        }
        return new ParseOutcome(plan, List.of());
    }

    private static boolean isTimeout(Throwable e) {
        Throwable t = e;
        int depth = 0;
        while (t != null && depth++ < 12) {
            if (t instanceof java.net.SocketTimeoutException || t instanceof java.net.http.HttpTimeoutException
                    || t instanceof java.util.concurrent.TimeoutException || t instanceof java.io.InterruptedIOException) {
                if (!(t instanceof java.io.InterruptedIOException) || t instanceof java.net.SocketTimeoutException
                        || t.getMessage() != null && t.getMessage().toLowerCase(Locale.ROOT).contains("timeout")) {
                    return true;
                }
            }
            String msg = t.getMessage();
            if (msg != null && (msg.toLowerCase(Locale.ROOT).contains("timeout")
                    || msg.toLowerCase(Locale.ROOT).contains("timed out"))) {
                return true;
            }
            t = t.getCause();
        }
        return false;
    }

    private static String safeMsg(Throwable e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        return truncate(m, 200);
    }

    // ==================== LLM advisory（PLAN §1.2：只建议，不决定；诚实降级） ====================

    /**
     * workflow.form.prefill 确定性抽取完成后的模型字段建议。
     * 同名确定性字段一律过滤（不覆盖）；模型失败/不可用/超预算时返回 DEGRADED/SKIPPED 的 llm 块，
     * 不抛异常、不影响确定性步骤成功。
     */
    public AdvisoryResult advisePrefill(String tenantId, String userPrompt, Map<String, Object> deterministicData,
                                        AgentManifest manifest, int usedTokens, long deadlineMs) {
        AdviceCall call = invokeAdvice(tenantId,
                "你是流程智能发起助手。根据用户原文与确定性抽取结果，补充表单字段建议。只输出严格 JSON 对象："
                        + "{\"suggestions\":[{\"field\":\"字段key\",\"value\":\"建议值\",\"confidence\":0.0到1.0}]}；"
                        + "禁止 Markdown 代码围栏与解释文字；不得输出与确定性结果同名字段。",
                "用户原文：\n" + truncate(userPrompt == null ? "" : userPrompt, 3000)
                        + "\n\n确定性抽取结果（仅供参考，不得覆盖）：\n"
                        + AiJson.toJson(deterministicData == null ? Map.of() : deterministicData),
                manifest, usedTokens, deadlineMs);
        Map<String, Object> payload = new LinkedHashMap<>();
        Map<String, Object> llm = llmBlock(call);
        if (!call.ok()) {
            payload.put("modelSuggestions", List.of());
            payload.put("llm", llm);
            return new AdvisoryResult(payload, call.promptTokens(), call.completionTokens(),
                    call.model(), call.provider());
        }
        Set<String> existingKeys = deterministicFieldKeys(deterministicData);
        List<Map<String, Object>> accepted = new ArrayList<>();
        for (Map<String, Object> suggestion : parseSuggestions(call.content())) {
            String field = str(suggestion.get("field"));
            Object value = suggestion.get("value");
            if (field.isEmpty() || existingKeys.contains(field)) {
                // 同名字段以确定性抽取为准，模型建议不得覆盖
                continue;
            }
            if (value == null || value instanceof Map<?, ?> || value instanceof List<?>) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("field", field);
            item.put("value", value);
            item.put("origin", "MODEL");
            item.put("confidence", clampConfidence(suggestion.get("confidence")));
            item.put("advisory", true);
            accepted.add(item);
        }
        payload.put("modelSuggestions", accepted);
        llm.put("status", "USED");
        llm.put("code", null);
        llm.put("notice", "AI 模型建议，仅供参考；同名字段以确定性抽取结果为准");
        payload.put("llm", llm);
        return new AdvisoryResult(payload, call.promptTokens(), call.completionTokens(),
                call.model(), call.provider());
    }

    /**
     * workflow 只读步骤（precheck/task.brief/route.evaluate）的 LLM 评审意见。
     * 独立 llmReview 块，绝不改写 verdict/riskLevel/eligible/routeMode 等确定性字段；
     * 模型失败时 llmReview 仍返回（空建议 + DEGRADED/SKIPPED 说明），确定性结论原样保留。
     */
    public AdvisoryResult reviewReadStep(String tenantId, String actionCode, Map<String, Object> deterministicData,
                                        AgentManifest manifest, int usedTokens, long deadlineMs) {
        String actionLabel = "workflow.task.brief".equals(actionCode) ? "审批摘要"
                : "workflow.route.evaluate".equals(actionCode) ? "风险路由" : "流程预审";
        AdviceCall call = invokeAdvice(tenantId,
                "你是流程审批" + actionLabel + "评审助手，只产出 advisory 建议，不得改变规则引擎结论。"
                        + "基于给定的确定性规则结果输出严格 JSON 对象："
                        + "{\"summary\":\"中文总体看法\",\"riskPoints\":[\"风险点\"],\"suggestions\":[\"建议\"]}；"
                        + "禁止 Markdown 代码围栏与解释文字；不得编造数据，数据不足时明确说明。",
                "动作：" + actionCode + "\n确定性规则结果（结论字段不得被修改）：\n"
                        + AiJson.toJson(deterministicData == null ? Map.of() : deterministicData),
                manifest, usedTokens, deadlineMs);
        Map<String, Object> llm = llmBlock(call);
        Map<String, Object> review = new LinkedHashMap<>();
        review.put("advisory", true);
        review.put("notice", "AI 建议，不改变规则结论");
        review.put("model", call.model());
        review.put("latencyMs", call.latencyMs());
        if (call.ok()) {
            JsonNode node = parseJsonObject(call.content());
            review.put("summary", node == null ? null : textOrNull(node, "summary"));
            review.put("riskPoints", toStringList(node == null ? null : node.get("riskPoints")));
            review.put("suggestions", toStringList(node == null ? null : node.get("suggestions")));
            llm.put("status", "USED");
            llm.put("code", null);
            llm.put("notice", "AI 建议，不改变规则结论");
        } else {
            review.put("summary", null);
            review.put("riskPoints", List.of());
            review.put("suggestions", List.of());
        }
        review.put("llm", llm);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("llmReview", review);
        payload.put("llm", llm);
        return new AdvisoryResult(payload, call.promptTokens(), call.completionTokens(),
                call.model(), call.provider());
    }

    private record AdviceCall(boolean ok, String status, String code, String notice, String content,
                              int promptTokens, int completionTokens, String model, String provider,
                              long latencyMs) {
    }

    private AdviceCall invokeAdvice(String tenantId, String systemPrompt, String userContent,
                                    AgentManifest manifest, int usedTokens, long deadlineMs) {
        long start = System.currentTimeMillis();
        if (deadlineMs > 0 && start > deadlineMs) {
            return degraded("AI_BUDGET_EXCEEDED", "运行时长预算已用尽，AI 模型未参与，以下为确定性结果",
                    0, 0, null, null, start);
        }
        if (manifest != null && usedTokens >= manifest.maxTokensPerTask()) {
            return degraded("AI_BUDGET_EXCEEDED", "模型 token 预算已用尽（max_tokens_per_task="
                    + manifest.maxTokensPerTask() + "），AI 模型未参与，以下为确定性结果",
                    0, 0, null, null, start);
        }
        ModelConnection conn;
        try {
            conn = workflowEngine.resolveConn(tenantId, null);
        } catch (RuntimeException e) {
            conn = null;
        }
        if (conn == null) {
            return new AdviceCall(false, "SKIPPED", "AI_MODEL_UNAVAILABLE",
                    "未配置可用对话模型，AI 模型未参与，以下为确定性结果", null, 0, 0, null, null,
                    System.currentTimeMillis() - start);
        }
        String provider = conn.provider().provider().code();
        String model = conn.model().modelKey();
        List<ChatMessage> messages = List.of(ChatMessage.system(systemPrompt), ChatMessage.user(userContent));
        AiLlmGateway.StreamResult res;
        try {
            res = gateway.stream(conn, messages, List.of(), 900, 0.1,
                    new StreamOptions(null, null, 30_000L), null);
        } catch (RuntimeException e) {
            if (isTimeout(e)) {
                return degraded("AI_MODEL_TIMEOUT", "AI 模型调用超时，AI 模型未参与/失败，以下为确定性结果",
                        0, 0, model, provider, start);
            }
            return degraded("AI_MODEL_UNAVAILABLE", "AI 模型调用失败，AI 模型未参与/失败，以下为确定性结果："
                    + truncate(safeMsg(e), 120), 0, 0, model, provider, start);
        }
        int pt = res != null && res.usage() != null ? res.usage().promptTokens() : 0;
        int ct = res != null && res.usage() != null ? res.usage().completionTokens() : 0;
        if (manifest != null && usedTokens + pt + ct > manifest.maxTokensPerTask()) {
            return degraded("AI_BUDGET_EXCEEDED", "模型调用 token 超出预算 max_tokens_per_task="
                    + manifest.maxTokensPerTask() + "，建议结果已丢弃，以下为确定性结果",
                    pt, ct, model, provider, start);
        }
        String content = res == null || res.content() == null ? "" : res.content().trim();
        if (content.isEmpty()) {
            return degraded("AI_MODEL_OUTPUT_INVALID", "AI 模型返回为空，AI 模型未参与/失败，以下为确定性结果",
                    pt, ct, model, provider, start);
        }
        return new AdviceCall(true, "USED", null, null, content, pt, ct, model, provider,
                System.currentTimeMillis() - start);
    }

    private static AdviceCall degraded(String code, String notice, int pt, int ct, String model, String provider,
                                      long start) {
        return new AdviceCall(false, "DEGRADED", code, notice, null, pt, ct, model, provider,
                System.currentTimeMillis() - start);
    }

    private static Map<String, Object> llmBlock(AdviceCall call) {
        Map<String, Object> llm = new LinkedHashMap<>();
        llm.put("status", call.status());
        llm.put("code", call.code());
        llm.put("notice", call.notice());
        if (call.model() != null) {
            llm.put("model", call.model());
        }
        return llm;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseSuggestions(String content) {
        JsonNode root = parseJsonObject(content);
        if (root == null || !root.path("suggestions").isArray()) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (JsonNode item : root.path("suggestions")) {
            if (item == null || !item.isObject()) {
                continue;
            }
            try {
                out.add(mapper.convertValue(item,
                        new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
                        }));
            } catch (Exception ignore) {
                // 单条非法建议丢弃，不影响其它建议
            }
        }
        return out;
    }

    private JsonNode parseJsonObject(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        String raw = content.trim();
        if (raw.startsWith("```")) {
            int firstBrace = raw.indexOf('{');
            int lastBrace = raw.lastIndexOf('}');
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                raw = raw.substring(firstBrace, lastBrace + 1);
            }
        }
        try {
            JsonNode node = mapper.readTree(raw);
            return node != null && node.isObject() ? node : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static Set<String> deterministicFieldKeys(Map<String, Object> data) {
        Set<String> keys = new HashSet<>();
        if (data != null && data.get("fields") instanceof List<?> fields) {
            for (Object f : fields) {
                if (f instanceof Map<?, ?> fm && fm.get("key") != null) {
                    keys.add(String.valueOf(fm.get("key")));
                }
            }
        }
        return keys;
    }

    private static double clampConfidence(Object raw) {
        if (raw instanceof Number n) {
            double v = n.doubleValue();
            if (Double.isFinite(v)) {
                return Math.max(0.0, Math.min(1.0, v));
            }
        }
        return 0.6;
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    private static List<Object> toStringList(JsonNode array) {
        List<Object> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                if (item == null || item.isNull()) {
                    continue;
                }
                if (item.isValueNode()) {
                    out.add(item.asText());
                } else {
                    out.add(STATIC_MAPPER.convertValue(item, Object.class));
                }
            }
        }
        return out;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }
}
