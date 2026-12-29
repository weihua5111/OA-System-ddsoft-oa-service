package org.flowengine.workai.application.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.service.AiRunPlanner.PlanResult;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiChainSupport;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.application.support.AiRunFailure;
import org.flowengine.workai.application.support.AiRunSpecCatalog;
import org.flowengine.workai.application.support.AiRunSpecCatalog.ActionSpec;
import org.flowengine.workai.application.support.AiRunSpecCatalog.AgentManifest;
import org.flowengine.workai.domain.model.ai.AiModels.Conversation;
import org.flowengine.workai.domain.model.ai.AiModels.Approval;
import org.flowengine.workai.domain.model.ai.AiRunModels.AgentRun;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunApproval;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunEvent;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiRunRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;

/**
 * Agent Runtime 应用服务（规范 §8.2 / §8.3 / §9）：
 * 运行创建（幂等/会话归属/Manifest 校验）→ 后台规划（确定性规则或模型）→ 逐步执行
 * （只读直接执行；写步骤停步确认 → 可选人工审批 → 仅执行一次）→ SSE 事件持久化；
 * 审批复用 fe_ai_approval 单一台账与现有审批中心端点，由 {@link #approveRun}/{@link #rejectRun}/
 * {@link #cancelRunApproval} 桥接执行。
 */
@Service
public class AiRunAppService {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final String APPROVAL_ROUTE = "/workai/my/approvals";
    private static final String FALLBACK_ROUTE = "/workflow/workflow/task";

    private final AiRunRepository runRepo;
    private final AiChatRepository chatRepo;
    private final OaActionGateway actionGateway;
    private final AiRunPlanner planner;
    private final AiRunBlockComposer blocks;
    private final AiRunSpecCatalog catalog;
    private final ExecutorService executor;
    private final String defaultAgent;
    private final long sseHeartbeatMs;

    public AiRunAppService(AiRunRepository runRepo, AiChatRepository chatRepo, OaActionGateway actionGateway,
                           AiRunPlanner planner, AiRunBlockComposer blocks, AiRunSpecCatalog catalog,
                           @Value("${flowengine.workai.run.default-agent:workflow-copilot}") String defaultAgent,
                           @Value("${flowengine.workai.run.max-concurrency:8}") int maxConcurrency,
                           @Value("${flowengine.workai.run.queue-capacity:64}") int queueCapacity,
                           @Value("${flowengine.workai.run.sse-heartbeat-ms:15000}") long sseHeartbeatMs) {
        this.runRepo = runRepo;
        this.chatRepo = chatRepo;
        this.actionGateway = actionGateway;
        this.planner = planner;
        this.blocks = blocks;
        this.catalog = catalog;
        this.defaultAgent = defaultAgent == null || defaultAgent.isBlank() ? "workflow-copilot" : defaultAgent.trim();
        this.sseHeartbeatMs = sseHeartbeatMs;
        int pool = Math.max(1, maxConcurrency);
        AtomicInteger seq = new AtomicInteger();
        ThreadFactory factory = r -> {
            Thread t = new Thread(r, "ai-run-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        this.executor = new ThreadPoolExecutor(pool, pool, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(Math.max(1, queueCapacity)), factory,
                new ThreadPoolExecutor.AbortPolicy());
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    public long sseHeartbeatMs() {
        return sseHeartbeatMs;
    }

    // ==================== 公开 API ====================

    /** POST /workai/assistant/runs */
    public Map<String, Object> create(AiContext ctx, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        String prompt = trim(in.get("prompt"));
        if (prompt.isEmpty() || prompt.length() > 8000) {
            throw svc(new AiRunFailure("AI_RUN_INPUT_INVALID", "prompt 必填，长度 1~8000 字符", 422, false));
        }
        String mode = normalizeMode(in.get("mode"));
        if (mode == null) {
            throw svc(new AiRunFailure("AI_RUN_INPUT_INVALID", "mode 仅允许 auto|model|hybrid|demo", 422, false));
        }
        String agentName = trim(in.get("agent"));
        if (agentName.isEmpty()) {
            agentName = defaultAgent;
        }
        AgentManifest manifest = catalog.agent(agentName);
        if (manifest == null) {
            throw svc(new AiRunFailure("AI_RUN_INPUT_INVALID", "Agent 未登记（spec/agents 中不存在）: " + agentName, 422, false));
        }
        Long conversationId = AiIds.parseLong(in.get("conversationId"));
        if (in.get("conversationId") != null && !trim(in.get("conversationId")).isEmpty() && conversationId == null) {
            throw svc(new AiRunFailure("AI_RUN_INPUT_INVALID", "conversationId 非法", 422, false));
        }
        if (conversationId != null) {
            Conversation conv = chatRepo.findConversation(ctx.tenantId(), conversationId);
            if (conv == null || !ctx.userId().equals(conv.userId())) {
                throw svc(new AiRunFailure("AI_RUN_FORBIDDEN", "会话不存在或无权访问", 403, false));
            }
        }
        String client = truncate(trim(in.get("client")), 64);
        Map<String, Object> contextMap = asMap(in.get("context"));
        String clientRequestId = truncate(trim(in.get("clientRequestId")), 128);
        if (!clientRequestId.isEmpty()) {
            AgentRun existing = runRepo.findRunByClientRequest(ctx.tenantId(), ctx.userId(), clientRequestId);
            if (existing != null) {
                return createView(existing);
            }
        }
        long runId = AiIds.next();
        String runCode = newRunCode(runId);
        boolean demo = "demo".equals(mode);
        LocalDateTime now = LocalDateTime.now();
        AgentRun run = new AgentRun();
        run.setId(runId);
        run.setRunCode(runCode);
        run.setConversationId(conversationId);
        run.setUserId(ctx.userId());
        run.setTriggerType("RUN");
        run.setStatus("planning");
        run.setRunMode(mode);
        run.setAgentCode(agentName);
        run.setClient(client.isEmpty() ? null : client);
        run.setClientRequestId(clientRequestId.isEmpty() ? null : clientRequestId);
        run.setInputText(prompt);
        run.setContextJson(contextMap.isEmpty() ? null : AiJson.toJson(contextMap));
        run.setStateJson(AiJson.toJson(initState()));
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("mode", mode);
        // hybrid 在规划完成前先按确定性规划器占位，规划结果返回后由 runEngine 按 llmMeta 覆盖
        meta.put("planner", "model".equals(mode) ? AiRunPlanner.LLM_PLANNER_ID : AiRunPlanner.DETERMINISTIC_PLANNER_ID);
        if ("hybrid".equals(mode)) {
            meta.put("requestedMode", "hybrid");
        }
        meta.put("provider", null);
        meta.put("model", null);
        meta.put("promptVersion", AiRunPlanner.PROMPT_VERSION);
        meta.put("startedAt", nowIso());
        meta.put("completedAt", null);
        meta.put("elapsedMs", 0);
        meta.put("stepCount", 0);
        meta.put("repairedPlan", false);
        run.setMetaJson(AiJson.toJson(meta));
        run.setCreateTime(now);
        try {
            runRepo.insertRun(ctx.tenantId(), run);
        } catch (DataIntegrityViolationException dup) {
            if (!clientRequestId.isEmpty()) {
                AgentRun existing = runRepo.findRunByClientRequest(ctx.tenantId(), ctx.userId(), clientRequestId);
                if (existing != null) {
                    return createView(existing);
                }
            }
            throw svc(new AiRunFailure("AI_RUN_CONFLICT", "创建运行冲突，请重试", 409, false));
        }
        appendEvent(ctx.tenantId(), runId, "run.started",
                ev("run.started", runCode, kv("prompt", prompt, "demo", demo)));
        long startedMs = System.currentTimeMillis();
        final String fPrompt = prompt;
        final String fMode = mode;
        submit(() -> runEngine(ctx.tenantId(), runId, fPrompt, contextMap, fMode, manifest, demo, startedMs));
        return createView(run);
    }

    /** GET /workai/assistant/runs/{runId} */
    public Map<String, Object> getRun(AiContext ctx, String runCode) {
        return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
    }

    /** GET /workai/assistant/runs/{runId}/events 的 SSE 轮询支撑：校验归属并返回运行主行。 */
    public AgentRun streamRun(AiContext ctx, String runCode) {
        return requireOwnedRun(ctx, runCode);
    }

    /** 读取 seq &gt; afterSeq 的事件（SSE 重放/续传）。 */
    public List<RunEvent> eventsAfter(AiContext ctx, String runCode, int afterSeq) {
        AgentRun run = requireOwnedRun(ctx, runCode);
        return runRepo.listEvents(ctx.tenantId(), run.getId(), Math.max(0, afterSeq), 200);
    }

    /** POST /workai/assistant/runs/{runId}/confirm */
    public Map<String, Object> confirm(AiContext ctx, String runCode, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        String stepId = trim(in.get("stepId"));
        String proposalId = trim(in.get("proposalId"));
        String decision = trim(in.get("decision")).toUpperCase(java.util.Locale.ROOT);
        String idemKey = trim(in.get("idempotencyKey"));
        String comment = truncate(trim(in.get("comment")), 300);
        if (stepId.isEmpty() || proposalId.isEmpty() || idemKey.isEmpty()
                || !("CONFIRM".equals(decision) || "REJECT".equals(decision))) {
            throw svc(new AiRunFailure("AI_RUN_INPUT_INVALID",
                    "stepId/proposalId/idempotencyKey 必填，decision 仅允许 CONFIRM|REJECT", 422, false));
        }
        AgentRun run = requireOwnedRun(ctx, runCode);
        Map<String, Object> state = stateOf(run);
        // 1) 同 idempotencyKey 重放：返回当前视图，不重复创建审批/执行
        if (hasConfirmHistory(state, stepId, proposalId, idemKey)) {
            return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
        }
        // 2) 已存在该 step/proposal 的确认记录（不同 key）→ 冲突；CONFIRM 重放（同 key）→ 幂等返回
        for (RunApproval ra : runRepo.listRunApprovalsByRun(ctx.tenantId(), run.getRunCode())) {
            if (stepId.equals(ra.getStepId()) && proposalId.equals(ra.getProposalId())) {
                if (idemKey.equals(confirmKeyOf(ra))) {
                    return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
                }
                throw svc(new AiRunFailure("AI_RUN_CONFLICT", "该提案已确认处理，不能重复提交", 409, false));
            }
        }
        if (!"awaiting_confirm".equals(run.getStatus())) {
            throw svc(new AiRunFailure("AI_RUN_CONFLICT", "运行当前状态 " + run.getStatus() + " 不允许确认", 409, false));
        }
        Map<String, Object> pending = AiJson.map(run.getPendingProposalJson());
        if (pending.isEmpty() || !stepId.equals(str(pending.get("stepId")))
                || !proposalId.equals(str(pending.get("id")))) {
            throw svc(new AiRunFailure("AI_RUN_CONFLICT", "stepId/proposalId 与当前待确认提案不匹配", 409, false));
        }
        long startedMs = startedMsOf(run);
        boolean demo = demoOf(run);
        boolean uiClient = isUiClient(run.getClient());
        RunCtx c = new RunCtx(ctx.tenantId(), run.getId(), run.getRunCode(), run.getUserId(), demo, uiClient,
                startedMs, AiJson.map(run.getMetaJson()), state);

        if ("REJECT".equals(decision)) {
            // 拒绝：零写入（不创建审批、不调用 ActionGateway、不写业务表）
            recordConfirmHistory(c.state, stepId, proposalId, idemKey, "REJECT");
            AgentRun fresh = runRepo.findRun(ctx.tenantId(), run.getId());
            if (fresh != null) {
                fresh.setStateJson(AiJson.toJson(c.state));
                appendEvent(ctx.tenantId(), fresh.getId(), "run.completed",
                        ev("run.completed", fresh.getRunCode(), kv("summary", summaryForReject(pending),
                                "outcome", "REJECTED", "demo", demo)));
                fresh.setStatus("completed");
                fresh.setSummary(summaryForReject(pending));
                fresh.setOutputText(summaryForReject(pending));
                fresh.setPendingProposalJson(null);
                fresh.setFinishedTime(LocalDateTime.now());
                fresh.setDurationMs((int) Math.max(0, System.currentTimeMillis() - startedMs));
                c.meta.put("completedAt", nowIso());
                c.meta.put("elapsedMs", Math.max(0, System.currentTimeMillis() - startedMs));
                fresh.setMetaJson(AiJson.toJson(c.meta));
                runRepo.updateRun(ctx.tenantId(), fresh);
            }
            return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
        }

        // CONFIRM：先持久化服务端确认记录（fe_ai_approval.status=CONFIRMED）
        String cap = str(pending.get("capabilityId"));
        ActionSpec spec = catalog.action(cap);
        if (spec == null) {
            throw svc(new AiRunFailure("AI_TOOL_NOT_ALLOWED", "能力未登记：" + cap, 403, false));
        }
        AgentManifest manifest = catalog.agent(run.getAgentCode());
        boolean requiresApproval = spec.requiresHumanApproval()
                || (manifest != null && manifest.requiresHumanFor().contains(spec.risk()));
        int required = "L4".equalsIgnoreCase(spec.risk()) ? 2 : 1;
        Map<String, Object> args = asMap(pending.get("params"));
        String paramsJson = AiJson.toJson(args);
        LocalDateTime now = LocalDateTime.now();
        RunApproval ra = new RunApproval();
        ra.setId(AiIds.next());
        ra.setRunId(run.getId());
        ra.setRunCode(run.getRunCode());
        ra.setConversationId(run.getConversationId());
        ra.setUserId(run.getUserId());
        ra.setDeptId(ctx.deptId());
        ra.setToolCode(cap);
        ra.setToolName(spec.displayName());
        ra.setParamsJson(paramsJson);
        ra.setParamsDigest(AiRules.digest(paramsJson));
        ra.setSummary(truncate(spec.displayName() + "：" + paramsJson, 900));
        ra.setStatus("CONFIRMED");
        ra.setStepId(stepId);
        ra.setProposalId(proposalId);
        ra.setIdempotencyKey(str(pending.get("idempotencyKey")));
        ra.setRisk(spec.risk());
        ra.setRequiredApprovals(required);
        ra.setReviewRound(0);
        ra.setConfirmedBy(ctx.userId());
        ra.setConfirmedAt(now);
        ra.setExpireTime(now.plusHours(24));
        Map<String, Object> resume = new LinkedHashMap<>();
        resume.put("confirmIdempotencyKey", idemKey);
        resume.put("confirmStepId", stepId);
        resume.put("confirmProposalId", proposalId);
        resume.put("confirmComment", comment);
        resume.put("confirmDecision", decision);
        ra.setResumeJson(AiJson.toJson(resume));
        ra.setCreateTime(now);
        runRepo.insertRunApproval(ctx.tenantId(), ra);
        recordConfirmHistory(c.state, stepId, proposalId, idemKey, "CONFIRM");

        if (requiresApproval) {
            int rows = runRepo.markRunApprovalPending(ctx.tenantId(), ra.getId(), ra.getExpireTime(), required, null);
            if (rows == 0) {
                throw svc(new AiRunFailure("AI_RUN_CONFLICT", "确认状态更新冲突，请刷新后重试", 409, false));
            }
            Map<String, Object> approvalProposal = new LinkedHashMap<>(pending);
            approvalProposal.put("state", "pending_approval");
            approvalProposal.put("approvalId", String.valueOf(ra.getId()));
            AgentRun fresh = runRepo.findRun(ctx.tenantId(), run.getId());
            if (fresh != null) {
                fresh.setStatus("awaiting_approval");
                fresh.setPendingProposalJson(AiJson.toJson(approvalProposal));
                fresh.setStateJson(AiJson.toJson(c.state));
                runRepo.updateRun(ctx.tenantId(), fresh);
            }
            appendEvent(ctx.tenantId(), run.getId(), "approval.required",
                    ev("approval.required", run.getRunCode(), kv("proposal", approvalProposal, "demo", demo)));
            return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
        }

        // 无需人工审批：CAS CONFIRMED→APPROVED 后以当前用户身份执行一次
        int claimed = runRepo.claimRunApprovalExecution(ctx.tenantId(), ra.getId(), ctx.userId());
        if (claimed == 0) {
            throw svc(new AiRunFailure("AI_RUN_CONFLICT", "确认执行冲突，请刷新查看运行状态", 409, false));
        }
        AgentRun fresh = runRepo.findRun(ctx.tenantId(), run.getId());
        if (fresh == null) {
            throw svc(new AiRunFailure("AI_RUN_NOT_FOUND", "运行不存在", 404, false));
        }
        fresh.setStatus("executing");
        fresh.setStateJson(AiJson.toJson(c.state));
        runRepo.updateRun(ctx.tenantId(), fresh);
        ExecOutcome outcome = executeConfirmedWrite(c, ra, args);
        afterWriteOutcome(c, fresh, ra, pending, spec, outcome);
        return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
    }

    /** POST /workai/assistant/runs/{runId}/cancel */
    public Map<String, Object> cancel(AiContext ctx, String runCode, Map<String, Object> body) {
        AgentRun run = runRepo.findRunByCode(ctx.tenantId(), runCode);
        if (run == null) {
            throw svc(new AiRunFailure("AI_RUN_NOT_FOUND", "运行不存在", 404, false));
        }
        if (!ctx.admin() && !ctx.userId().equals(run.getUserId())) {
            throw svc(new AiRunFailure("AI_RUN_FORBIDDEN", "无权操作该运行", 403, false));
        }
        if (isTerminal(run.getStatus())) {
            return view(run, ctx.tenantId());
        }
        String reason = body == null ? "" : truncate(trim(body.get("reason")), 200);
        cancelRunInternal(ctx.tenantId(), run, ctx.userId(), reason.isEmpty() ? "用户取消" : reason);
        return view(requireOwnedRun(ctx, runCode), ctx.tenantId());
    }

    /**
     * POST /workai/assistant/runs/{runCode}/retry（PLAN §1.1.6）：
     * 仅 failed 可重试；复用落盘 plan，从失败步（state.failedStepIndex / currentStepIndex / meta 记录，
     * 缺省取首个尚无 stepResults 的步骤）重新执行；meta 写 retryOf/startIndex/retryCount。
     * 非 failed 或重试已在进行（状态已同步翻转为 planning/executing 等）→ 409 AI_RUN_NOT_RETRYABLE。
     * 同 run 重置，保留失败步之前的 stepResults 供链式占位符解析，不新建 run、不复制业务数据。
     */
    public Map<String, Object> retry(AiContext ctx, String runCode, Map<String, Object> body) {
        AgentRun run = requireOwnedRun(ctx, runCode);
        if (!"failed".equals(run.getStatus())) {
            throw svc(new AiRunFailure("AI_RUN_NOT_RETRYABLE",
                    "仅 failed 状态的运行可重试，当前状态：" + run.getStatus(), 409, false));
        }
        List<Map<String, Object>> plan = planOf(run);
        if (plan.isEmpty()) {
            throw svc(new AiRunFailure("AI_RUN_NOT_RETRYABLE",
                    "该运行没有已落盘的计划（plan_json 为空），无法从失败步重试", 409, false));
        }
        AgentManifest manifest = catalog.agent(run.getAgentCode());
        if (manifest == null) {
            manifest = catalog.agent(defaultAgent);
        }
        if (manifest == null) {
            throw svc(new AiRunFailure("AI_RUN_NOT_RETRYABLE", "运行所属 Agent 清单不可用，无法重试", 409, false));
        }
        String tenant = ctx.tenantId();
        Map<String, Object> meta = AiJson.map(run.getMetaJson());
        Map<String, Object> state = stateOf(run);
        int startIndex = resolveRetryStartIndex(state, meta, plan);

        long nowMs = System.currentTimeMillis();
        // 同步翻转状态：重复/并发重试立即被上面的非 failed 校验拦截（409 AI_RUN_NOT_RETRYABLE）
        meta.put("retryOf", run.getRunCode());
        meta.put("startIndex", startIndex);
        meta.put("retryCount", intOf(meta.get("retryCount"), 0) + 1);
        meta.put("retriedAt", nowIso());
        meta.put("completedAt", null);
        meta.put("elapsedMs", 0);
        meta.put("startedAt", OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS).format(ISO));
        pruneStepResultsFrom(state, startIndex, plan);
        state.put("failedStepIndex", null);
        state.put("currentStepIndex", startIndex);
        state.put("retryStartIndex", startIndex);

        AgentRun fresh = runRepo.findRun(tenant, run.getId());
        if (fresh == null) {
            throw svc(new AiRunFailure("AI_RUN_NOT_FOUND", "运行不存在", 404, false));
        }
        fresh.setStatus("planning");
        fresh.setErrorCode(null);
        fresh.setErrorMessage(null);
        fresh.setErrorRetryable(false);
        fresh.setPendingProposalJson(null);
        fresh.setFinishedTime(null);
        fresh.setDurationMs(0);
        fresh.setSummary(null);
        fresh.setOutputText(null);
        fresh.setMetaJson(AiJson.toJson(meta));
        fresh.setStateJson(AiJson.toJson(state));
        runRepo.updateRun(tenant, fresh);
        appendEvent(tenant, fresh.getId(), "run.retry",
                ev("run.retry", fresh.getRunCode(), kv("retryOf", fresh.getRunCode(),
                        "startIndex", startIndex, "retryCount", meta.get("retryCount"), "demo", demoOf(fresh))));

        final AgentManifest fm = manifest;
        RunCtx c = new RunCtx(tenant, fresh.getId(), fresh.getRunCode(), fresh.getUserId(), demoOf(fresh),
                isUiClient(fresh.getClient()), nowMs, meta, state);
        final AgentRun finalFresh = fresh;
        submit(() -> {
            try {
                executePlanFrom(c, finalFresh, plan, startIndex, fm);
            } catch (AiRunFailure f) {
                failRun(c, f.code(), f.getMessage(), f.retryable());
            } catch (Exception e) {
                failRun(c, "ACTION_EXECUTION_FAILED", safe(e.getMessage()), true);
            }
        });
        return view(runRepo.findRun(tenant, run.getId()), tenant);
    }

    private int resolveRetryStartIndex(Map<String, Object> state, Map<String, Object> meta,
                                       List<Map<String, Object>> plan) {
        Integer idx = intOrNull(state.get("failedStepIndex"));
        if (idx == null) {
            idx = intOrNull(meta.get("failedStepIndex"));
        }
        if (idx == null) {
            idx = intOrNull(state.get("currentStepIndex"));
        }
        if (idx == null) {
            Map<String, Object> sr = stepResults(state);
            for (int i = 0; i < plan.size(); i++) {
                String sid = str(plan.get(i).get("stepId"));
                if (!sid.isEmpty() && !sr.containsKey(sid)) {
                    idx = i;
                    break;
                }
            }
        }
        if (idx == null) {
            idx = 0;
        }
        return Math.max(0, Math.min(idx, plan.size() - 1));
    }

    private static Integer intOrNull(Object v) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (v == null || String.valueOf(v).isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static void pruneStepResultsFrom(Map<String, Object> state, int startIndex,
                                             List<Map<String, Object>> plan) {
        Map<String, Object> sr = stepResults(state);
        for (int i = startIndex; i < plan.size(); i++) {
            String sid = str(plan.get(i).get("stepId"));
            if (!sid.isEmpty()) {
                sr.remove(sid);
            }
        }
    }

    // ==================== 审批桥接（供 AiApprovalAppService 调用） ====================

    /** 是否为 Run 审批记录（非 Run 审批返回 null）。 */
    public RunApproval findRunApproval(String tenantId, Long approvalId) {
        if (tenantId == null || approvalId == null) {
            return null;
        }
        return runRepo.findRunApproval(tenantId, approvalId);
    }

    /** 审批通过（个人/管理端共用）：L3/L4 禁自审批、L4 双人复核、仅执行一次。 */
    public Map<String, Object> approveRun(AiContext ctx, Long approvalId) {
        String tenant = ctx.tenantId();
        chatRepo.expireApprovals(tenant);
        RunApproval ra = runRepo.findRunApproval(tenant, approvalId);
        if (ra == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在", 404);
        }
        AgentRun run = runRepo.findRun(tenant, ra.getRunId());
        if (run == null) {
            throw svc(new AiRunFailure("AI_RUN_NOT_FOUND", "运行不存在", 404, false));
        }
        assertRunApprover(ctx, ra);
        if ("EXPIRED".equals(ra.getStatus())) {
            expireRun(tenant, run, ra);
            throw new ServiceException("[ACTION_APPROVAL_EXPIRED] 审批已过期，未执行写操作", 409);
        }
        if (!"PENDING".equals(ra.getStatus())) {
            if (isApprovalTerminal(ra.getStatus()) && ctx.userId().equals(ra.getApproverId())) {
                return approvalView(tenant, approvalId);
            }
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表", 409);
        }
        if (!"awaiting_approval".equals(run.getStatus())) {
            throw new ServiceException("[AI_RUN_CONFLICT] 运行状态 " + run.getStatus() + " 不允许审批", 409);
        }
        int required = Math.max(1, ra.getRequiredApprovals());
        if (containsCsv(ra.getApproverIds(), ctx.userId())) {
            // 同人重复审批计为一次：不推进轮次、不执行
            return approvalView(tenant, approvalId);
        }
        RunApproval cur = ra;
        boolean won = false;
        boolean finalApprove = false;
        for (int attempt = 0; attempt < 3 && !won; attempt++) {
            if ("EXPIRED".equals(cur.getStatus())) {
                expireRun(tenant, run, cur);
                throw new ServiceException("[ACTION_APPROVAL_EXPIRED] 审批已过期，未执行写操作", 409);
            }
            if (!"PENDING".equals(cur.getStatus())) {
                break;
            }
            int expected = cur.getReviewRound();
            finalApprove = (expected + 1) >= required;
            String newCsv = appendCsv(cur.getApproverIds(), ctx.userId());
            int rows = runRepo.recordRunApprovalVote(tenant, approvalId, ctx.userId(), expected, finalApprove, newCsv);
            if (rows == 1) {
                won = true;
                break;
            }
            cur = runRepo.findRunApproval(tenant, approvalId);
            if (cur == null) {
                throw new ServiceException("[AI_APPROVAL_001] 审批单不存在", 404);
            }
            if ("EXPIRED".equals(cur.getStatus())) {
                expireRun(tenant, run, cur);
                throw new ServiceException("[ACTION_APPROVAL_EXPIRED] 审批已过期，未执行写操作", 409);
            }
            if (containsCsv(cur.getApproverIds(), ctx.userId())) {
                return approvalView(tenant, approvalId);
            }
            if (!"PENDING".equals(cur.getStatus())) {
                throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表", 409);
            }
        }
        if (!won) {
            throw new ServiceException("[AI_RUN_CONFLICT] 审批并发冲突，请刷新后重试", 409);
        }
        if (!finalApprove) {
            // L4 第一位审批人通过：保持 awaiting_approval，等待第二位不同审批人
            return approvalView(tenant, approvalId);
        }
        // 全部审批通过：以申请人身份执行原 proposal 一次
        AgentRun fresh = runRepo.findRun(tenant, run.getId());
        if (fresh == null) {
            throw svc(new AiRunFailure("AI_RUN_NOT_FOUND", "运行不存在", 404, false));
        }
        if (isTerminal(fresh.getStatus())) {
            return approvalView(tenant, approvalId);
        }
        ActionSpec spec = catalog.action(ra.getToolCode());
        if (spec == null) {
            spec = new ActionSpec(ra.getToolCode(), "1.0.0", ra.getToolName(), "", "COMMAND", ra.getRisk(),
                    true, false, true, false, "", "", List.of());
        }
        Map<String, Object> args = AiJson.map(ra.getParamsJson());
        Map<String, Object> proposal = AiJson.map(fresh.getPendingProposalJson());
        if (proposal.isEmpty()) {
            proposal = new LinkedHashMap<>();
            proposal.put("id", ra.getProposalId());
            proposal.put("stepId", ra.getStepId());
            proposal.put("capabilityId", ra.getToolCode());
            proposal.put("actionLabel", ra.getToolName());
            proposal.put("params", args);
            proposal.put("idempotencyKey", ra.getIdempotencyKey());
        }
        startApprovalExecution(ctx, fresh, ra, proposal, spec, args);
        return approvalView(tenant, approvalId);
    }

    private void startApprovalExecution(AiContext ctx, AgentRun run, RunApproval ra, Map<String, Object> proposal,
                                        ActionSpec spec, Map<String, Object> args) {
        RunCtx c = new RunCtx(ctx.tenantId(), run.getId(), run.getRunCode(), run.getUserId(), demoOf(run),
                isUiClient(run.getClient()), startedMsOf(run), AiJson.map(run.getMetaJson()), stateOf(run));
        run.setStatus("executing");
        run.setStateJson(AiJson.toJson(c.state));
        runRepo.updateRun(ctx.tenantId(), run);
        ExecOutcome outcome = executeConfirmedWrite(c, ra, args);
        afterWriteOutcome(c, run, ra, proposal, spec, outcome);
    }

    /** 审批驳回：不执行写操作，运行 completed(outcome=REJECTED)。 */
    public Map<String, Object> rejectRun(AiContext ctx, Long approvalId, String reason) {
        String tenant = ctx.tenantId();
        chatRepo.expireApprovals(tenant);
        RunApproval ra = runRepo.findRunApproval(tenant, approvalId);
        if (ra == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在", 404);
        }
        assertRunApprover(ctx, ra);
        if ("EXPIRED".equals(ra.getStatus())) {
            AgentRun run = runRepo.findRun(tenant, ra.getRunId());
            if (run != null) {
                expireRun(tenant, run, ra);
            }
            throw new ServiceException("[ACTION_APPROVAL_EXPIRED] 审批已过期，未执行写操作", 409);
        }
        if (!"PENDING".equals(ra.getStatus())) {
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表", 409);
        }
        String safeReason = truncate(reason == null ? "" : reason.trim(), 300);
        int rows = runRepo.rejectRunApproval(tenant, approvalId, ctx.userId(), safeReason);
        if (rows == 0) {
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表", 409);
        }
        AgentRun run = runRepo.findRun(tenant, ra.getRunId());
        if (run != null && !isTerminal(run.getStatus())) {
            RunCtx c = new RunCtx(tenant, run.getId(), run.getRunCode(), run.getUserId(), demoOf(run),
                    isUiClient(run.getClient()), startedMsOf(run), AiJson.map(run.getMetaJson()), stateOf(run));
            String summary = "审批被驳回，未执行「" + ra.getToolName() + "」"
                    + (safeReason.isBlank() ? "" : "：" + safeReason);
            finishCompleted(c, summary, "REJECTED");
        }
        return approvalView(tenant, approvalId);
    }

    /** 审批中心取消（申请人取消自己的审批单，或管理员取消）：取消审批并终止运行。 */
    public Map<String, Object> cancelRunApproval(AiContext ctx, Long approvalId) {
        String tenant = ctx.tenantId();
        RunApproval ra = runRepo.findRunApproval(tenant, approvalId);
        if (ra == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在", 404);
        }
        if (!ctx.admin() && !ctx.userId().equals(ra.getUserId())) {
            throw new ServiceException("[AI_APPROVAL_003] 只能取消自己提交的审批", 403);
        }
        int rows = runRepo.cancelRunApproval(tenant, approvalId, ctx.userId());
        if (rows == 0) {
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表", 409);
        }
        AgentRun run = runRepo.findRun(tenant, ra.getRunId());
        if (run != null && !isTerminal(run.getStatus())) {
            cancelRunInternal(tenant, run, ctx.userId(), "取消审批");
        }
        return approvalView(tenant, approvalId);
    }

    // ==================== 计划执行 ====================

    private void runEngine(String tenantId, Long runId, String prompt, Map<String, Object> context, String mode,
                           AgentManifest manifest, boolean demo, long startedMs) {
        AgentRun run = runRepo.findRun(tenantId, runId);
        if (run == null) {
            return;
        }
        String runCode = run.getRunCode();
        boolean uiClient = isUiClient(run.getClient());
        Map<String, Object> meta = AiJson.map(run.getMetaJson());
        Map<String, Object> state = stateOf(run);
        RunCtx c = new RunCtx(tenantId, runId, runCode, run.getUserId(), demo, uiClient, startedMs, meta, state);
        try {
            // 预算：当日累计成本
            LocalDateTime dayStart = LocalDate.now().atStartOfDay();
            BigDecimal spent = runRepo.costSince(tenantId, manifest.agent(), dayStart);
            if (spent != null && spent.doubleValue() >= manifest.maxCostCnyPerDay()) {
                throw new AiRunFailure("AI_BUDGET_EXCEEDED",
                        "当日成本 " + spent + " 已达预算上限 max_cost_cny_per_day=" + manifest.maxCostCnyPerDay(), 429, false);
            }
            long deadline = startedMs + Math.max(1, manifest.maxDurationSeconds()) * 1000L;
            PlanResult pr = planner.plan(tenantId, mode, prompt, context, manifest);
            meta.put("planner", pr.planner());
            meta.put("provider", pr.provider());
            meta.put("model", pr.model());
            meta.put("promptVersion", pr.promptVersion());
            meta.put("repairedPlan", pr.repairedPlan());
            meta.put("stepCount", pr.plan().size());
            meta.put("elapsedMs", Math.max(0, System.currentTimeMillis() - startedMs));
            // PLAN §1.2 hybrid 诚实降级元数据 + plan.degraded 事件
            applyPlannerLlmMeta(c, pr);
            int planTokens = pr.promptTokens() + pr.completionTokens();
            if (planTokens > 0) {
                run.setPromptTokens(run.getPromptTokens() + pr.promptTokens());
                run.setCompletionTokens(run.getCompletionTokens() + pr.completionTokens());
                run.setTotalTokens(run.getTotalTokens() + planTokens);
                meta.put("plannerTokens", planTokens);
                meta.put("tokens", run.getTotalTokens());
            }
            run.setMetaJson(AiJson.toJson(meta));
            run.setModelName(pr.model());
            if (planTokens > manifest.maxTokensPerTask()) {
                throw new AiRunFailure("AI_BUDGET_EXCEEDED", "规划消耗 token 超出预算 max_tokens_per_task="
                        + manifest.maxTokensPerTask(), 429, false);
            }
            // 计划校验：能力已登记 + Agent 白名单/风险 + 输入 Schema + 步数上限 + 链式引用（统一入口）
            planner.validateExecutable(pr.plan(), manifest);
            if (System.currentTimeMillis() > deadline) {
                throw new AiRunFailure("AI_RUN_TIMEOUT",
                        "运行超出预算时长 max_duration_seconds=" + manifest.maxDurationSeconds(), 504, true);
            }
            AgentRun fresh = runRepo.findRun(tenantId, runId);
            if (fresh == null || isTerminal(fresh.getStatus())) {
                return;
            }
            fresh.setPlanJson(AiJson.toJson(pr.plan()));
            fresh.setMetaJson(AiJson.toJson(meta));
            fresh.setStateJson(AiJson.toJson(state));
            runRepo.updateRun(tenantId, fresh);
            appendEvent(tenantId, runId, "plan.created",
                    ev("plan.created", runCode, kv("plan", pr.plan(), "demo", demo)));
            if (pr.plan().isEmpty()) {
                String summary = "未获取到数据：未匹配到可执行能力，请补充业务对象或描述后重试，或前往经典页面处理。";
                finishCompleted(c, summary, null);
                return;
            }
            executePlanFrom(c, fresh, pr.plan(), 0, manifest);
        } catch (AiRunFailure f) {
            failRun(c, f.code(), f.getMessage(), f.retryable());
        } catch (Exception e) {
            failRun(c, "ACTION_EXECUTION_FAILED",
                    e.getMessage() == null ? "运行执行异常" : e.getMessage(), true);
        }
    }

    private void executePlanFrom(RunCtx c, AgentRun run, List<Map<String, Object>> plan, int startIndex,
                                 AgentManifest manifest) {
        long deadline = c.startedMs + Math.max(1, manifest.maxDurationSeconds()) * 1000L;
        for (int i = startIndex; i < plan.size(); i++) {
            AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
            if (fresh == null || isTerminal(fresh.getStatus())) {
                return;
            }
            if (System.currentTimeMillis() > deadline) {
                failRun(c, "AI_RUN_TIMEOUT", "运行超出预算时长 max_duration_seconds="
                        + manifest.maxDurationSeconds() + "，已停止后续步骤", true);
                return;
            }
            Map<String, Object> step = plan.get(i);
            String stepId = str(step.get("stepId"));
            String cap = str(step.get("capabilityId"));
            Map<String, Object> rawArgs = asMap(step.get("args"));
            ActionSpec spec = catalog.action(cap);
            if (spec == null) {
                failRun(c, "AI_PLAN_INVALID", "计划步骤引用了未注册能力：" + cap, true);
                return;
            }
            // PLAN §1.1：执行前从已完成前序步骤结果解析 {{steps.<id>.<path>}} 占位符
            c.state.put("currentStepIndex", i);
            Map<String, Object> args;
            try {
                AiChainSupport.ResolveResult resolved =
                        AiChainSupport.resolveArgs(rawArgs, stepResults(c.state), stepId);
                args = resolved.args();
                if (!resolved.resolved().isEmpty()) {
                    appendEvent(c.tenantId, c.runId, "chain.resolved",
                            ev("chain.resolved", c.runCode, kv("stepId", stepId,
                                    "resolved", chainRefSummary(resolved.resolved()), "demo", c.demo)));
                }
            } catch (AiRunFailure chain) {
                // 该步及依赖它的后续步骤不执行：直接失败终止（循环不再继续）
                c.state.put("failedStepIndex", i);
                failRun(c, chain.code(), chain.getMessage(), chain.retryable());
                return;
            }
            if (isWriteSpec(spec)) {
                awaitConfirmation(c, fresh, step, spec, args, i);
                return;
            }
            executeReadStep(c, fresh, step, spec, args, manifest);
        }
        AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
        if (fresh != null && !isTerminal(fresh.getStatus())) {
            finishCompleted(c, buildSummary(c), null);
        }
    }

    private void executeReadStep(RunCtx c, AgentRun run, Map<String, Object> step, ActionSpec spec,
                                 Map<String, Object> args, AgentManifest manifest) {
        String stepId = str(step.get("stepId"));
        if (System.currentTimeMillis() - c.startedMs > Math.max(1, manifest.maxDurationSeconds()) * 1000L) {
            failRun(c, "AI_RUN_TIMEOUT", "运行超出预算时长 max_duration_seconds="
                    + manifest.maxDurationSeconds(), true);
            return;
        }
        appendEvent(c.tenantId, c.runId, "tool.started",
                ev("tool.started", c.runCode, kv("stepId", stepId, "capabilityId", spec.code(), "demo", c.demo)));
        run.setStatus("calling");
        run.setStateJson(AiJson.toJson(c.state));
        runRepo.updateRun(c.tenantId, run);
        Map<String, Object> out;
        try {
            out = actionGateway.runAsApplicant(c.tenantId, c.userId, () -> actionGateway.invokeAction(c.tenantId,
                    c.userId, spec.code(), null, args, c.runCode + ":" + stepId + ":read", true, null, false));
        } catch (ServiceException e) {
            String msg = safe(e.getMessage());
            throw new AiRunFailure(extractCode(msg, "ACTION_EXECUTION_FAILED"), msg, 409, false);
        } catch (RuntimeException e) {
            throw new AiRunFailure("ACTION_EXECUTION_FAILED", safe(e.getMessage()), 409, false);
        }
        String status = str(out == null ? null : out.get("status"));
        String traceId = str(out == null ? null : out.get("traceId"));
        if (!"SUCCESS".equals(status)) {
            String code = out == null ? null : str(out.get("code"));
            String msg = out == null ? null : str(out.get("message"));
            throw new AiRunFailure(firstNonBlank(code, "ACTION_EXECUTION_FAILED"),
                    firstNonBlank(msg, "只读动作执行失败"), 409, false);
        }
        Map<String, Object> data = asMap(out.get("result"));
        List<Object> sourceRefs = new ArrayList<>();
        if (data.get("sourceRefs") instanceof List<?> l) {
            sourceRefs.addAll(l);
        }
        boolean dataReady = !(data.get("dataReady") instanceof Boolean b) || b;
        String notice = data.get("notice") == null ? null : String.valueOf(data.get("notice"));
        List<Map<String, Object>> blks = blocks.composeReadBlocks(spec.code(), data, sourceRefs);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("blocks", blks);
        result.put("sourceRefs", sourceRefs);
        result.put("dataReady", dataReady);
        result.put("notice", notice);
        result.put("data", data);
        result.put("actionProposal", null);
        result.put("traceId", traceId);
        result.put("demo", c.demo);
        // PLAN §1.1：以动作 result 载荷（out.result / 事件 result.data）作为链式占位符取值根
        stepResults(c.state).put(stepId, data);
        // PLAN §1.2：LLM 抽取建议/评审意见仅作 advisory 附加字段，模型失败不影响确定性步骤成功
        applyAdvisory(c, run, spec, data, result, manifest);
        appendEvent(c.tenantId, c.runId, "tool.completed",
                ev("tool.completed", c.runCode, kv("stepId", stepId, "capabilityId", spec.code(),
                        "result", result, "demo", c.demo)));
        if (c.uiClient) {
            for (Map<String, Object> b : blks) {
                appendEvent(c.tenantId, c.runId, "block.upsert",
                        ev("block.upsert", c.runCode, kv("block", b, "demo", c.demo)));
            }
        }
        addSourceRefs(c.state, sourceRefs);
        Object count = data.get("count");
        Object returned = data.get("returned");
        // R3：列表类能力 count=业务总数、returned=本次返回条数（分页）；总数>返回数时如实写「共 N 条，本次返回 M 条」。
        String countText;
        if (count instanceof Number cn && returned instanceof Number rn && rn.intValue() < cn.intValue()) {
            countText = "共 " + cn + " 条，本次返回 " + rn + " 条";
        } else {
            countText = "返回 " + (count != null ? count : "0") + " 条";
        }
        String note = spec.displayName() + "：" + countText
                + (dataReady ? "" : "（" + firstNonBlank(notice, "无数据") + "）");
        addNote(c.state, note);
        AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
        if (fresh != null && !isTerminal(fresh.getStatus())) {
            fresh.setStateJson(AiJson.toJson(c.state));
            fresh.setStatus("streaming");
            runRepo.updateRun(c.tenantId, fresh);
        }
    }

    private void awaitConfirmation(RunCtx c, AgentRun run, Map<String, Object> step, ActionSpec spec,
                                   Map<String, Object> args, int index) {
        String stepId = str(step.get("stepId"));
        appendEvent(c.tenantId, c.runId, "tool.started",
                ev("tool.started", c.runCode, kv("stepId", stepId, "capabilityId", spec.code(), "demo", c.demo)));
        String proposalId = "prop-" + stepId;
        String idempotencyKey = spec.code() + ":" + c.runCode + ":" + stepId;
        String reason = str(step.get("reason"));
        Map<String, Object> proposal = buildProposal(c, spec, args, proposalId, idempotencyKey, reason,
                "pending_confirmation", null);
        List<Object> sourceRefs = listOf(proposal.get("sourceRefs"));
        List<Map<String, Object>> blks = blocks.composeProposalBlocks(proposal, sourceRefs);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("blocks", blks);
        result.put("sourceRefs", sourceRefs);
        result.put("dataReady", false);
        result.put("notice", "该操作为写操作，需人工确认后才会执行；当前尚未写入任何数据");
        result.put("data", null);
        result.put("actionProposal", proposal);
        result.put("traceId", null);
        result.put("demo", c.demo);
        appendEvent(c.tenantId, c.runId, "tool.completed",
                ev("tool.completed", c.runCode, kv("stepId", stepId, "capabilityId", spec.code(),
                        "result", result, "demo", c.demo)));
        appendEvent(c.tenantId, c.runId, "approval.required",
                ev("approval.required", c.runCode, kv("proposal", new LinkedHashMap<>(proposal), "demo", c.demo)));
        if (c.uiClient) {
            for (Map<String, Object> b : blks) {
                appendEvent(c.tenantId, c.runId, "block.upsert",
                        ev("block.upsert", c.runCode, kv("block", b, "demo", c.demo)));
            }
        }
        c.state.put("planIndex", index);
        c.state.put("nextIndex", index + 1);
        AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
        if (fresh == null || isTerminal(fresh.getStatus())) {
            return;
        }
        fresh.setStatus("awaiting_confirm");
        fresh.setPendingProposalJson(AiJson.toJson(proposal));
        fresh.setStateJson(AiJson.toJson(c.state));
        runRepo.updateRun(c.tenantId, fresh);
    }

    // ==================== 写执行 ====================

    private void afterWriteOutcome(RunCtx c, AgentRun run, RunApproval ra, Map<String, Object> proposal,
                                   ActionSpec spec, ExecOutcome outcome) {
        AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
        if (fresh == null) {
            return;
        }
        if (isTerminal(fresh.getStatus())) {
            // 已被取消：不再追加事件，保持取消终态
            return;
        }
        if (!outcome.ok) {
            runRepo.finishRunApproval(c.tenantId, ra.getId(), "EXECUTION_FAILED", null,
                    truncate(outcome.message, 500), outcome.traceId);
            fresh.setPendingProposalJson(null);
            failRun(c, firstNonBlank(outcome.code, "ACTION_EXECUTION_FAILED"),
                    firstNonBlank(outcome.message, "写动作执行失败"), false);
            return;
        }
        runRepo.finishRunApproval(c.tenantId, ra.getId(), "EXECUTED",
                truncate(AiJson.toJson(outcome.data), 16000), null, outcome.traceId);
        List<Object> sourceRefs = new ArrayList<>();
        Map<String, Object> data = outcome.data == null ? Map.of() : outcome.data;
        if (data.get("instId") != null && !str(data.get("instId")).isBlank()) {
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("type", "D3WorkflowInstance");
            ref.put("id", str(data.get("instId")));
            ref.put("route", "/workflow/workflow/mine");
            sourceRefs.add(ref);
        } else if (data.get("id") != null && !str(data.get("id")).isBlank()) {
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("type", "workflowObject");
            ref.put("id", str(data.get("id")));
            sourceRefs.add(ref);
        } else if (outcome.traceId != null && !outcome.traceId.isBlank()) {
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("type", "ActionInvocation");
            ref.put("id", outcome.traceId);
            sourceRefs.add(ref);
        }
        addSourceRefs(c.state, sourceRefs);
        String label = spec == null ? ra.getToolName() : spec.displayName();
        List<Map<String, Object>> blks = blocks.composeExecutionBlocks(ra.getToolCode(), proposal, true,
                "已执行「" + label + "」");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("blocks", blks);
        result.put("sourceRefs", sourceRefs);
        result.put("dataReady", true);
        result.put("notice", null);
        result.put("data", data);
        result.put("actionProposal", null);
        result.put("traceId", outcome.traceId);
        result.put("demo", c.demo);
        appendEvent(c.tenantId, c.runId, "tool.completed",
                ev("tool.completed", c.runCode, kv("stepId", ra.getStepId(), "capabilityId", ra.getToolCode(),
                        "result", result, "demo", c.demo)));
        if (c.uiClient) {
            for (Map<String, Object> b : blks) {
                appendEvent(c.tenantId, c.runId, "block.upsert",
                        ev("block.upsert", c.runCode, kv("block", b, "demo", c.demo)));
            }
        }
        addNote(c.state, "已执行「" + label + "」");
        fresh.setPendingProposalJson(null);
        fresh.setStateJson(AiJson.toJson(c.state));
        List<Map<String, Object>> plan = planOf(fresh);
        int nextIndex = intOf(c.state.get("nextIndex"), plan.size());
        if (plan != null && nextIndex < plan.size()) {
            AgentManifest manifest = catalog.agent(fresh.getAgentCode());
            if (manifest == null) {
                manifest = catalog.agent(defaultAgent);
            }
            fresh.setStatus("executing");
            runRepo.updateRun(c.tenantId, fresh);
            if (manifest != null) {
                final AgentManifest fm = manifest;
                AgentRun finalFresh = fresh;
                submit(() -> {
                    try {
                        executePlanFrom(c, finalFresh, plan, nextIndex, fm);
                    } catch (AiRunFailure f) {
                        failRun(c, f.code(), f.getMessage(), f.retryable());
                    } catch (Exception e) {
                        failRun(c, "ACTION_EXECUTION_FAILED", safe(e.getMessage()), true);
                    }
                });
            } else {
                finishCompleted(c, buildSummary(c), null);
            }
            return;
        }
        finishCompleted(c, buildSummary(c), null);
    }

    private ExecOutcome executeConfirmedWrite(RunCtx c, RunApproval ra, Map<String, Object> args) {
        try {
            Map<String, Object> out = actionGateway.invokeActionRunConfirmed(c.tenantId, ra.getUserId(),
                    ra.getToolCode(), null, args, ra.getIdempotencyKey(), true, c.runCode, ra.getStepId(),
                    ra.getProposalId(), ra.getIdempotencyKey(), false);
            String status = str(out == null ? null : out.get("status"));
            String traceId = str(out == null ? null : out.get("traceId"));
            if ("SUCCESS".equals(status)) {
                return ExecOutcome.ok(asMap(out.get("result")), traceId);
            }
            return ExecOutcome.fail(firstNonBlank(out == null ? null : str(out.get("code")),
                    "ACTION_EXECUTION_FAILED"), firstNonBlank(out == null ? null : str(out.get("message")),
                    "动作执行失败"), traceId);
        } catch (ServiceException e) {
            String msg = safe(e.getMessage());
            return ExecOutcome.fail(extractCode(msg, "ACTION_EXECUTION_FAILED"), msg, null);
        } catch (RuntimeException e) {
            return ExecOutcome.fail("ACTION_EXECUTION_FAILED", safe(e.getMessage()), null);
        }
    }

    // ==================== 终态处理 ====================

    private void finishCompleted(RunCtx c, String summary, String outcome) {
        AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
        if (fresh == null || isTerminal(fresh.getStatus())) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        String safeSummary = truncate(summary == null ? "" : summary, 2000);
        Map<String, Object> eventFields = new LinkedHashMap<>();
        eventFields.put("summary", safeSummary);
        if (outcome != null) {
            eventFields.put("outcome", outcome);
        }
        eventFields.put("demo", c.demo);
        appendEvent(c.tenantId, c.runId, "run.completed", ev("run.completed", c.runCode, eventFields));
        c.meta.put("completedAt", nowIso());
        c.meta.put("elapsedMs", Math.max(0, nowMs - c.startedMs));
        fresh.setStatus("completed");
        fresh.setSummary(safeSummary);
        fresh.setOutputText(safeSummary);
        fresh.setPendingProposalJson(null);
        fresh.setErrorCode(null);
        fresh.setErrorMessage(null);
        fresh.setErrorRetryable(false);
        fresh.setMetaJson(AiJson.toJson(c.meta));
        fresh.setStateJson(AiJson.toJson(c.state));
        fresh.setDurationMs((int) Math.max(0, nowMs - c.startedMs));
        fresh.setFinishedTime(LocalDateTime.now());
        runRepo.updateRun(c.tenantId, fresh);
    }

    private void failRun(RunCtx c, String code, String message, boolean retryable) {
        AgentRun fresh = runRepo.findRun(c.tenantId, c.runId);
        if (fresh == null || isTerminal(fresh.getStatus())) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        String safeMsg = truncate(message == null ? "" : message, 500);
        String safeCode = truncate(code == null ? "AI_INTERNAL_ERROR" : code, 64);
        appendEvent(c.tenantId, c.runId, "run.failed",
                ev("run.failed", c.runCode, kv("code", safeCode, "message", safeMsg, "retryable", retryable,
                        "demo", c.demo)));
        c.meta.put("completedAt", nowIso());
        c.meta.put("elapsedMs", Math.max(0, nowMs - c.startedMs));
        fresh.setStatus("failed");
        fresh.setErrorCode(safeCode);
        fresh.setErrorMessage(safeMsg);
        fresh.setErrorRetryable(retryable);
        fresh.setPendingProposalJson(null);
        fresh.setMetaJson(AiJson.toJson(c.meta));
        fresh.setStateJson(AiJson.toJson(c.state));
        fresh.setDurationMs((int) Math.max(0, nowMs - c.startedMs));
        fresh.setFinishedTime(LocalDateTime.now());
        runRepo.updateRun(c.tenantId, fresh);
    }

    private void expireRun(String tenant, AgentRun run, RunApproval ra) {
        if (run == null || isTerminal(run.getStatus())) {
            return;
        }
        RunCtx c = new RunCtx(tenant, run.getId(), run.getRunCode(), run.getUserId(), demoOf(run),
                isUiClient(run.getClient()), startedMsOf(run), AiJson.map(run.getMetaJson()), stateOf(run));
        failRun(c, "ACTION_APPROVAL_EXPIRED", "审批已过期（超过有效期），未执行写操作", false);
    }

    private void cancelRunInternal(String tenant, AgentRun run, Long operatorId, String reason) {
        AgentRun fresh = runRepo.findRun(tenant, run.getId());
        if (fresh == null || isTerminal(fresh.getStatus())) {
            return;
        }
        runRepo.cancelRunApprovalsByRun(tenant, fresh.getRunCode(), operatorId);
        long startedMs = startedMsOf(fresh);
        String summary = reason == null || reason.isBlank() ? "用户取消运行" : reason;
        appendEvent(tenant, fresh.getId(), "run.cancelled",
                ev("run.cancelled", fresh.getRunCode(), kv("reason", truncate(summary, 200), "demo", demoOf(fresh))));
        fresh.setStatus("cancelled");
        fresh.setSummary(truncate(summary, 500));
        fresh.setPendingProposalJson(null);
        fresh.setFinishedTime(LocalDateTime.now());
        fresh.setDurationMs((int) Math.max(0, System.currentTimeMillis() - startedMs));
        runRepo.updateRun(tenant, fresh);
    }

    // ==================== 视图 ====================

    private Map<String, Object> createView(AgentRun run) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("runId", run.getRunCode());
        m.put("conversationId", run.getConversationId());
        m.put("agent", run.getAgentCode());
        m.put("status", run.getStatus());
        m.put("eventsUrl", "/workai/assistant/runs/" + run.getRunCode() + "/events");
        m.put("createdAt", iso(run.getCreateTime()));
        m.put("demo", demoOf(run));
        return m;
    }

    private Map<String, Object> view(AgentRun run, String tenantId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("runId", run.getRunCode());
        m.put("conversationId", run.getConversationId());
        m.put("agent", run.getAgentCode());
        m.put("status", run.getStatus());
        m.put("prompt", run.getInputText());
        m.put("plan", AiJson.list(run.getPlanJson()));
        m.put("summary", run.getSummary());
        if (run.getErrorCode() != null && !run.getErrorCode().isBlank()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("code", run.getErrorCode());
            err.put("message", run.getErrorMessage());
            err.put("retryable", run.isErrorRetryable());
            m.put("error", err);
        } else {
            m.put("error", null);
        }
        Map<String, Object> pending = AiJson.map(run.getPendingProposalJson());
        m.put("pendingProposal", pending.isEmpty() ? null : pending);
        List<Map<String, Object>> approvals = new ArrayList<>();
        for (RunApproval ra : runRepo.listRunApprovalsByRun(tenantId, run.getRunCode())) {
            approvals.add(runApprovalView(ra));
        }
        m.put("approvals", approvals);
        m.put("meta", AiJson.map(run.getMetaJson()));
        m.put("createdAt", iso(run.getCreateTime()));
        m.put("updatedAt", iso(run.getFinishedTime() != null ? run.getFinishedTime() : run.getCreateTime()));
        return m;
    }

    private static Map<String, Object> runApprovalView(RunApproval ra) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(ra.getId()));
        m.put("approvalId", String.valueOf(ra.getId()));
        m.put("proposalId", ra.getProposalId());
        m.put("stepId", ra.getStepId());
        m.put("toolCode", ra.getToolCode());
        m.put("toolName", ra.getToolName());
        m.put("status", ra.getStatus());
        m.put("risk", ra.getRisk());
        m.put("requiredApprovals", ra.getRequiredApprovals());
        m.put("reviewRound", ra.getReviewRound());
        m.put("approverIds", ra.getApproverIds());
        m.put("approverId", ra.getApproverId() == null ? null : String.valueOf(ra.getApproverId()));
        m.put("params", AiJson.map(ra.getParamsJson()));
        m.put("summary", ra.getSummary());
        m.put("rejectReason", ra.getRejectReason());
        m.put("resultText", ra.getResultText());
        m.put("errorMessage", ra.getErrorMessage());
        m.put("resultActionTraceId", ra.getResultActionTraceId());
        m.put("createTime", ra.getCreateTime());
        m.put("approveTime", ra.getApproveTime());
        m.put("expireTime", ra.getExpireTime());
        return m;
    }

    private Map<String, Object> approvalView(String tenantId, Long approvalId) {
        Approval a = chatRepo.findApproval(tenantId, approvalId);
        if (a != null) {
            return AiApprovalAppService.view(a);
        }
        RunApproval ra = runRepo.findRunApproval(tenantId, approvalId);
        return ra == null ? Map.of() : runApprovalView(ra);
    }

    // ==================== 辅助 ====================

    private AgentRun requireOwnedRun(AiContext ctx, String runCode) {
        AgentRun run = runRepo.findRunByCode(ctx.tenantId(), runCode);
        if (run == null) {
            throw new ServiceException("[AI_RUN_NOT_FOUND] 运行不存在", 404);
        }
        if (!ctx.admin() && ctx.userId() != null && !ctx.userId().equals(run.getUserId())) {
            throw new ServiceException("[AI_RUN_FORBIDDEN] 无权访问该运行", 403);
        }
        return run;
    }

    private Map<String, Object> buildProposal(RunCtx c, ActionSpec spec, Map<String, Object> args, String proposalId,
                                              String idempotencyKey, String reason, String state, String approvalId) {
        Map<String, Object> proposal = new LinkedHashMap<>();
        proposal.put("id", proposalId);
        proposal.put("stepId", proposalId.startsWith("prop-") ? proposalId.substring(5) : proposalId);
        proposal.put("capabilityId", spec.code());
        proposal.put("actionLabel", spec.displayName());
        proposal.put("params", args);
        proposal.put("paramsPreview", previewOf(args));
        proposal.put("riskLevel", riskLevelText(spec.risk()));
        proposal.put("approvalRoute", APPROVAL_ROUTE);
        proposal.put("idempotencyKey", idempotencyKey);
        proposal.put("sourceRefs", proposalSourceRefs(args, c));
        proposal.put("reason", reason == null ? "" : reason);
        proposal.put("state", state);
        if (approvalId != null) {
            proposal.put("approvalId", approvalId);
        }
        return proposal;
    }

    private List<Object> proposalSourceRefs(Map<String, Object> args, RunCtx c) {
        List<Object> refs = new ArrayList<>();
        AgentRun run = runRepo.findRun(c.tenantId, c.runId);
        Map<String, Object> context = run == null ? Map.of() : AiJson.map(run.getContextJson());
        if (context.get("objectRef") instanceof Map<?, ?> ref) {
            Map<String, Object> r = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ref.entrySet()) {
                r.put(String.valueOf(e.getKey()), e.getValue());
            }
            if (r.get("type") != null && r.get("id") != null) {
                refs.add(r);
            }
        }
        if (args.get("instId") != null && !str(args.get("instId")).isBlank()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("type", "workflowInstance");
            r.put("id", str(args.get("instId")));
            r.put("route", "/workflow/workflow/mine");
            refs.add(r);
        }
        if (args.get("taskId") != null && !str(args.get("taskId")).isBlank()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("type", "workflowTask");
            r.put("id", str(args.get("taskId")));
            r.put("route", "/workflow/workflow/task");
            refs.add(r);
        }
        return refs;
    }

    private Map<String, Object> previewOf(Map<String, Object> args) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : args.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Number || v instanceof Boolean) {
                out.put(e.getKey(), v);
            } else if (v == null) {
                out.put(e.getKey(), "");
            } else if (v instanceof Map<?, ?> || v instanceof List<?>) {
                out.put(e.getKey(), truncate(AiJson.toJson(v), 120));
            } else {
                out.put(e.getKey(), truncate(String.valueOf(v), 120));
            }
        }
        return out;
    }

    private String buildSummary(RunCtx c) {
        List<String> notes = new ArrayList<>();
        if (c.state.get("notes") instanceof List<?> l) {
            for (Object o : l) {
                if (o != null) {
                    notes.add(String.valueOf(o));
                }
            }
        }
        if (notes.isEmpty()) {
            return "未获取到数据：未匹配到可执行能力，请补充业务对象或描述后重试，或前往经典页面处理。";
        }
        StringBuilder sb = new StringBuilder(String.join("；", notes)).append("。");
        List<String> refs = new ArrayList<>();
        if (c.state.get("sourceRefs") instanceof List<?> l) {
            for (Object o : l) {
                if (o instanceof Map<?, ?> ref && ref.get("type") != null && ref.get("id") != null) {
                    refs.add(ref.get("type") + ":" + ref.get("id"));
                }
            }
        }
        if (!refs.isEmpty()) {
            List<String> pick = refs.size() > 3 ? refs.subList(0, 3) : refs;
            sb.append("来源：").append(String.join("、", pick));
        }
        return sb.toString();
    }

    private static Map<String, Object> initState() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("sourceRefs", new ArrayList<>());
        s.put("notes", new ArrayList<>());
        return s;
    }

    /** PLAN §1.2：把 planner 的 hybrid 降级元数据写入 meta，并在降级时追加 plan.degraded 事件。 */
    private void applyPlannerLlmMeta(RunCtx c, PlanResult pr) {
        Map<String, Object> llmMeta = pr.llmMeta();
        if (llmMeta == null || llmMeta.isEmpty()) {
            return;
        }
        c.meta.putAll(llmMeta);
        if (Boolean.TRUE.equals(llmMeta.get("llmDegraded"))) {
            Object err = llmMeta.get("llmError");
            String code = err instanceof Map<?, ?> em ? str(em.get("code")) : "AI_MODEL_UNAVAILABLE";
            String message = err instanceof Map<?, ?> em
                    ? str(em.get("message")) : "模型规划不可用，已降级为确定性规划";
            appendEvent(c.tenantId, c.runId, "plan.degraded",
                    ev("plan.degraded", c.runCode, kv("requestedMode", llmMeta.get("requestedMode"),
                            "code", code, "message", message, "planner", pr.planner(), "demo", c.demo)));
        }
    }

    /** PLAN §1.1：state.stepResults[stepId] 存放该步动作 result 载荷（占位符取值根）。 */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> stepResults(Map<String, Object> state) {
        Object o = state.get("stepResults");
        if (o instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            state.put("stepResults", out);
            return out;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        state.put("stepResults", out);
        return out;
    }

    private static List<Map<String, Object>> chainRefSummary(List<AiChainSupport.PlaceholderRef> refs) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (AiChainSupport.PlaceholderRef ref : refs) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("stepId", ref.stepId());
            item.put("path", ref.path());
            item.put("placeholder", ref.raw());
            out.add(item);
        }
        return out;
    }

    /**
     * PLAN §1.2 advisory：form.prefill 字段建议 + precheck/brief/route.evaluate 评审意见。
     * 只向 result 追加独立字段，绝不修改 result.data 内确定性结论；任何异常都降级为 llm 提示，不拖垮步骤。
     */
    private void applyAdvisory(RunCtx c, AgentRun run, ActionSpec spec, Map<String, Object> data,
                               Map<String, Object> result, AgentManifest manifest) {
        String code = spec.code();
        boolean prefill = "workflow.form.prefill".equals(code);
        boolean review = "workflow.precheck".equals(code) || "workflow.task.brief".equals(code)
                || "workflow.route.evaluate".equals(code);
        if (!prefill && !review) {
            return;
        }
        try {
            int usedTokens = intOf(c.meta.get("plannerTokens"), 0) + intOf(c.meta.get("llmTokens"), 0);
            long deadline = c.startedMs + Math.max(1, manifest.maxDurationSeconds()) * 1000L;
            AiRunPlanner.AdvisoryResult advice;
            if (prefill) {
                advice = planner.advisePrefill(c.tenantId, run.getInputText(), data, manifest, usedTokens, deadline);
            } else {
                advice = planner.reviewReadStep(c.tenantId, code, data, manifest, usedTokens, deadline);
            }
            if (advice == null || advice.payload() == null) {
                return;
            }
            result.putAll(advice.payload());
            int total = advice.promptTokens() + advice.completionTokens();
            if (total > 0) {
                c.meta.put("llmTokens", intOf(c.meta.get("llmTokens"), 0) + total);
                c.meta.put("tokens", intOf(c.meta.get("tokens"), 0) + total);
            }
        } catch (Exception e) {
            Map<String, Object> llm = new LinkedHashMap<>();
            llm.put("status", "DEGRADED");
            llm.put("code", "AI_MODEL_OUTPUT_INVALID");
            llm.put("notice", "AI 建议生成失败，AI 模型未参与/失败，以下为确定性结果："
                    + truncate(safe(e.getMessage()), 120));
            result.put("llm", llm);
            if (prefill) {
                result.putIfAbsent("modelSuggestions", List.of());
            } else {
                Map<String, Object> reviewBlock = new LinkedHashMap<>();
                reviewBlock.put("advisory", true);
                reviewBlock.put("notice", "AI 建议，不改变规则结论");
                reviewBlock.put("summary", null);
                reviewBlock.put("riskPoints", List.of());
                reviewBlock.put("suggestions", List.of());
                reviewBlock.put("llm", llm);
                result.putIfAbsent("llmReview", reviewBlock);
            }
        }
    }

    private static Map<String, Object> stateOf(AgentRun run) {
        Map<String, Object> s = AiJson.map(run.getStateJson());
        if (!(s.get("sourceRefs") instanceof List<?>)) {
            s.put("sourceRefs", new ArrayList<>());
        }
        if (!(s.get("notes") instanceof List<?>)) {
            s.put("notes", new ArrayList<>());
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    private static void addSourceRefs(Map<String, Object> state, List<Object> refs) {
        if (refs == null || refs.isEmpty()) {
            return;
        }
        List<Object> list = state.get("sourceRefs") instanceof List<?> l ? new ArrayList<>((List<Object>) l)
                : new ArrayList<>();
        for (Object r : refs) {
            if (r instanceof Map<?, ?> m && m.get("type") != null && m.get("id") != null) {
                boolean dup = false;
                for (Object ex : list) {
                    if (ex instanceof Map<?, ?> em && String.valueOf(em.get("type")).equals(String.valueOf(m.get("type")))
                            && String.valueOf(em.get("id")).equals(String.valueOf(m.get("id")))) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    list.add(r);
                }
            }
        }
        state.put("sourceRefs", list);
    }

    @SuppressWarnings("unchecked")
    private static void addNote(Map<String, Object> state, String note) {
        if (note == null || note.isBlank()) {
            return;
        }
        List<Object> list = state.get("notes") instanceof List<?> l ? new ArrayList<>((List<Object>) l)
                : new ArrayList<>();
        list.add(truncate(note, 300));
        state.put("notes", list);
    }

    private static boolean hasConfirmHistory(Map<String, Object> state, String stepId, String proposalId,
                                             String idemKey) {
        if (state.get("confirmHistory") instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> m && idemKey.equals(String.valueOf(m.get("idempotencyKey")))
                        && stepId.equals(String.valueOf(m.get("stepId")))
                        && proposalId.equals(String.valueOf(m.get("proposalId")))) {
                    return true;
                }
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static void recordConfirmHistory(Map<String, Object> state, String stepId, String proposalId,
                                             String idemKey, String decision) {
        List<Object> list = state.get("confirmHistory") instanceof List<?> l ? new ArrayList<>((List<Object>) l)
                : new ArrayList<>();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("stepId", stepId);
        item.put("proposalId", proposalId);
        item.put("idempotencyKey", idemKey);
        item.put("decision", decision);
        item.put("at", nowIso());
        list.add(item);
        state.put("confirmHistory", list);
    }

    private static String confirmKeyOf(RunApproval ra) {
        Map<String, Object> resume = AiJson.map(ra.getResumeJson());
        Object k = resume.get("confirmIdempotencyKey");
        return k == null ? null : String.valueOf(k);
    }

    private static String summaryForReject(Map<String, Object> pending) {
        return "用户拒绝，未执行：" + firstNonBlank(str(pending.get("actionLabel")), str(pending.get("capabilityId")));
    }

    private static void assertRunApprover(AiContext ctx, RunApproval ra) {
        Long applicant = ra.getUserId();
        Long uid = ctx.userId();
        String risk = ra.getRisk() == null ? "" : ra.getRisk().trim().toUpperCase(java.util.Locale.ROOT);
        boolean high = "L3".equals(risk) || "L4".equals(risk);
        boolean inList = containsCsv(ra.getApproverIds(), uid);
        if (high) {
            if (uid == null || uid.equals(applicant)) {
                throw new ServiceException("[AI_APPROVAL_FORBIDDEN] L3/L4 审批人不得是申请人本人", 403);
            }
            if (!ctx.admin() && !inList) {
                throw new ServiceException("[AI_APPROVAL_FORBIDDEN] 当前用户无权审批该审批单", 403);
            }
        } else if (uid == null || (!uid.equals(applicant) && !ctx.admin() && !inList)) {
            throw new ServiceException("[AI_APPROVAL_FORBIDDEN] 当前用户无权审批该审批单", 403);
        }
    }

    private static boolean containsCsv(String csv, Long userId) {
        if (csv == null || csv.isBlank() || userId == null) {
            return false;
        }
        for (String part : csv.split(",")) {
            if (part.trim().equals(String.valueOf(userId))) {
                return true;
            }
        }
        return false;
    }

    private static String appendCsv(String csv, Long userId) {
        String uid = String.valueOf(userId);
        if (csv == null || csv.isBlank()) {
            return uid;
        }
        if (containsCsv(csv, userId)) {
            return csv;
        }
        return csv + "," + uid;
    }

    private static boolean isTerminal(String status) {
        return "completed".equals(status) || "failed".equals(status) || "cancelled".equals(status);
    }

    private static boolean isApprovalTerminal(String status) {
        return "EXECUTED".equals(status) || "EXECUTION_FAILED".equals(status) || "FAILED".equals(status)
                || "REJECTED".equals(status) || "CANCELLED".equals(status) || "EXPIRED".equals(status);
    }

    private static boolean isWriteSpec(ActionSpec spec) {
        return !"QUERY".equalsIgnoreCase(spec.capabilityType()) || !"L0".equalsIgnoreCase(spec.risk());
    }

    private static String riskLevelText(String risk) {
        int rank = AiRunSpecCatalog.riskRank(risk);
        if (rank <= 1) {
            return "LOW";
        }
        if (rank == 2) {
            return "MID";
        }
        return "HIGH";
    }

    private static boolean isUiClient(String client) {
        if (client == null || client.isBlank()) {
            return false;
        }
        String c = client.toLowerCase(java.util.Locale.ROOT);
        return c.contains("web") || c.contains("ui") || c.equals("im") || c.contains("app");
    }

    private static boolean demoOf(AgentRun run) {
        return "demo".equals(run.getRunMode());
    }

    private static long startedMsOf(AgentRun run) {
        Map<String, Object> meta = AiJson.map(run.getMetaJson());
        String started = str(meta.get("startedAt"));
        if (!started.isBlank()) {
            try {
                return OffsetDateTime.parse(started).toInstant().toEpochMilli();
            } catch (Exception ignore) {
                // 回退到 createTime
            }
        }
        if (run.getCreateTime() != null) {
            return run.getCreateTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        return System.currentTimeMillis();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> planOf(AgentRun run) {
        List<Object> raw = AiJson.list(run.getPlanJson());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : raw) {
            if (o instanceof Map<?, ?> m) {
                Map<String, Object> item = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    item.put(String.valueOf(e.getKey()), e.getValue());
                }
                out.add(item);
            }
        }
        return out;
    }

    private void submit(Runnable task) {
        try {
            executor.submit(task);
        } catch (RejectedExecutionException e) {
            throw new ServiceException("[AI_RUN_CONFLICT] AI 运行队列已满，请稍后重试", 429);
        }
    }

    private static ServiceException svc(AiRunFailure f) {
        return new ServiceException("[" + f.code() + "] " + f.getMessage(), f.httpCode());
    }

    private static String newRunCode(long runId) {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        return "run-" + date + "-" + Long.toString(runId, 36);
    }

    private static String normalizeMode(Object raw) {
        String mode = raw == null || String.valueOf(raw).isBlank() ? "auto"
                : String.valueOf(raw).trim().toLowerCase(java.util.Locale.ROOT);
        return switch (mode) {
            case "auto", "model", "hybrid", "demo" -> mode;
            default -> null;
        };
    }

    private static Map<String, Object> ev(String type, String runCode, Map<String, Object> fields) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("runId", runCode);
        if (fields != null) {
            m.putAll(fields);
        }
        m.put("at", nowIso());
        return m;
    }

    private static Map<String, Object> kv(Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            m.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return m;
    }

    private void appendEvent(String tenantId, Long runId, String type, Map<String, Object> payload) {
        runRepo.appendEvent(tenantId, runId, type, AiJson.toJson(payload));
    }

    private static List<Object> listOf(Object v) {
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object o : l) {
                out.add(o);
            }
            return out;
        }
        return new ArrayList<>();
    }

    private static Map<String, Object> asMap(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            return out;
        }
        return new LinkedHashMap<>();
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String trim(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String safe(String s) {
        if (s == null) {
            return "";
        }
        return AiRules.maskSensitive(AiRules.truncate(s, 300));
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "";
    }

    private static int intOf(Object v, int def) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? def : Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String extractCode(String message, String def) {
        if (message == null) {
            return def;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[([A-Z][A-Z0-9_]{2,})\\]").matcher(message);
        return m.find() ? m.group(1) : def;
    }

    private static String iso(LocalDateTime t) {
        if (t == null) {
            return null;
        }
        return t.atZone(ZoneId.systemDefault()).toOffsetDateTime().truncatedTo(ChronoUnit.MILLIS).format(ISO);
    }

    private static String nowIso() {
        return OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS).format(ISO);
    }

    private record ExecOutcome(boolean ok, Map<String, Object> data, String traceId, String code, String message) {
        static ExecOutcome ok(Map<String, Object> data, String traceId) {
            return new ExecOutcome(true, data == null ? Map.of() : data, traceId, null, null);
        }

        static ExecOutcome fail(String code, String message, String traceId) {
            return new ExecOutcome(false, null, traceId, code, message);
        }
    }

    private final class RunCtx {
        final String tenantId;
        final Long runId;
        final String runCode;
        final Long userId;
        final boolean demo;
        final boolean uiClient;
        final long startedMs;
        final Map<String, Object> meta;
        final Map<String, Object> state;

        RunCtx(String tenantId, Long runId, String runCode, Long userId, boolean demo, boolean uiClient,
               long startedMs, Map<String, Object> meta, Map<String, Object> state) {
            this.tenantId = tenantId;
            this.runId = runId;
            this.runCode = runCode;
            this.userId = userId;
            this.demo = demo;
            this.uiClient = uiClient;
            this.startedMs = startedMs;
            this.meta = meta;
            this.state = state;
        }
    }
}
