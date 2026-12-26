package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysAgentOsDeadLetter;
import org.flowengine.system.domain.SysAgentOsStep;
import org.flowengine.system.domain.SysAgentOsTask;
import org.flowengine.system.mapper.SysAgentOsDeadLetterMapper;
import org.flowengine.system.mapper.SysAgentOsStepMapper;
import org.flowengine.system.mapper.SysAgentOsTaskMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.AgentOsActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Agent OS：确定性 Planner / Supervisor / Critic，DAG 执行、Span 追踪、失败升级与重规划。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class AgentOsActionService implements AgentOsActionPort {

    private final SysAgentOsTaskMapper taskMapper;
    private final SysAgentOsStepMapper stepMapper;
    private final ObjectMapper objectMapper;
    private final SysAgentOsDeadLetterMapper deadLetterMapper;
    /** 步骤声明了 actionBindings 时，真实执行统一委派 Action 网关（Manifest/权限/Policy/风险/幂等/审计）。 */
    private final ActionGatewayActionPort actionGateway;
    private static final int TOKEN_CAP = 200_000;
    private static final BigDecimal COST_CAP = new BigDecimal("100");
    private static final long TIME_CAP_MS = 600_000L;

    @Override
    public Map<String, Object> createTask(String taskType, String intent, String goal, Map<String, Object> inputs, Integer maxSteps, Map<String, Object> budgets) {
        LoginUser user = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (goal == null || goal.isBlank()) throw new ServiceException("[AGENT_GOAL_REQUIRED] goal 必填");
        String routedType = routeIntent(taskType, intent, goal);
        SysAgentOsTask t = new SysAgentOsTask();
        t.setTenantId(tenantId);
        t.setTaskType(routedType);
        t.setIntent(intent == null ? routedType : intent);
        t.setGoal(goal);
        t.setStatus("CREATED");
        t.setPlanVersion(1);
        t.setMaxSteps(maxSteps == null ? 12 : Math.max(1, Math.min(maxSteps, 30)));
        t.setGraphJson(write(Map.of("inputs", inputs == null ? Map.of() : inputs, "taskType", routedType)));
        t.setCreatedBy(user.getUserId());
        t.setCorrelationId(UUID.randomUUID().toString());
        LocalDateTime now = LocalDateTime.now();
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        Map<String, Object> b = budgets == null ? Map.of() : budgets;
        // 预算只能被收紧，客户端传入超上限值会被服务端钳制，防止预算绕过。
        t.setTokenBudget(clampInt(b.get("tokenBudget"), 8000, 100, TOKEN_CAP));
        t.setCostBudget(clampDecimal(b.get("costBudget"), new BigDecimal("1.0"), new BigDecimal("0.01"), COST_CAP));
        t.setTimeBudgetMs(clampLong(b.get("timeBudgetMs"), 60_000L, 100L, TIME_CAP_MS));
        t.setTokensUsed(0);
        t.setCostUsed(BigDecimal.ZERO);
        t.setBudgetStatus("OK");
        t.setDegraded(false);
        taskMapper.insert(t);
        List<SysAgentOsStep> steps = plan(t);
        savePlan(t, steps);
        return getTask(t.getTaskId());
    }

    @Override
    public Map<String, Object> executeTask(Long taskId) {
        requireWrite();
        SysAgentOsTask t = requireTask(taskId);
        if ("CANCELLED".equals(t.getStatus()) || "SUCCEEDED".equals(t.getStatus())) return getTask(taskId);
        LocalDateTime now = LocalDateTime.now();
        if (t.getStartedAt() == null) {
            t.setStartedAt(now);
            t.setDeadlineAt(now.plusNanos(t.getTimeBudgetMs() * 1_000_000L));
        }
        // 断点恢复：进程中断遗留的 RUNNING 步骤重新回到 PENDING。
        for (SysAgentOsStep s : steps(t.getTaskId())) {
            if ("RUNNING".equals(s.getStatus())) {
                s.setStatus("PENDING");
                touchStep(s);
            }
        }
        t.setStatus("RUNNING");
        t.setUpdatedAt(now);
        taskMapper.updateById(t);
        Map<String, Object> inputs = inputs(t);
        for (int guard = 0; guard < 64; guard++) {
            if ("CANCELLED".equals(requireTask(t.getTaskId()).getStatus())) return getTask(taskId);
            List<SysAgentOsStep> steps = steps(t.getTaskId());
            if (steps.stream().anyMatch(s -> "WAITING_HUMAN".equals(s.getStatus()))) {
                t.setStatus("WAITING_HUMAN");
                touch(t);
                return getTask(taskId);
            }
            if (steps.stream().allMatch(s -> "SUCCEEDED".equals(s.getStatus()))) {
                return finishSuccess(t, steps);
            }
            String budgetReason = budgetExceeded(t);
            if (budgetReason != null) {
                budgetFallback(t, steps, budgetReason);
                return getTask(taskId);
            }
            SysAgentOsStep ready = nextReady(steps);
            if (ready == null) {
                LocalDateTime retryAt = nextRetryAt(steps);
                if (retryAt != null) {
                    // 退避窗口未到：不再在事务内阻塞 sleep，交回调用方按 nextAttemptAt 再次驱动。
                    t.setStatus("RUNNING");
                    touch(t);
                    Map<String, Object> waiting = getTask(taskId);
                    waiting.put("retryScheduled", true);
                    waiting.put("nextAttemptAt", retryAt);
                    return waiting;
                }
                t.setStatus("FAILED");
                t.setEscalation("human_review");
                t.setResultJson(write(Map.of("error", "no_ready_step", "planVersion", t.getPlanVersion())));
                touch(t);
                return getTask(taskId);
            }
            if ("confirm".equals(ready.getAction()) && !Boolean.TRUE.equals(inputs.get("approved"))) {
                ready.setStatus("WAITING_HUMAN");
                ready.setSpanId(spanId());
                touchStep(ready);
                t.setStatus("WAITING_HUMAN");
                touch(t);
                return getTask(taskId);
            }
            boolean done = runStep(t, ready, steps, inputs);
            if (!done) {
                if ("WAITING_HUMAN".equals(ready.getStatus())) {
                    t.setStatus("WAITING_HUMAN");
                } else if ("FAILED".equals(ready.getStatus())) {
                    t.setStatus("FAILED");
                    t.setEscalation("human_review");
                    t.setResultJson(write(Map.of("error", ready.getError(), "escalation", "human_review")));
                }
                touch(t);
                return getTask(taskId);
            }
        }
        t.setStatus("FAILED");
        t.setEscalation("loop_guard");
        t.setResultJson(write(Map.of("error", "execution_guard_exceeded")));
        touch(t);
        return getTask(taskId);
    }

    @Override
    public Map<String, Object> getTask(Long taskId) {
        requireRead();
        SysAgentOsTask t = requireTask(taskId);
        List<Map<String, Object>> stepViews = new ArrayList<>();
        for (SysAgentOsStep s : steps(t.getTaskId())) stepViews.add(stepView(s));
        Map<String, Object> out = taskView(t);
        out.put("inputs", inputs(t));
        out.put("steps", stepViews);
        return out;
    }

    @Override
    public List<Map<String, Object>> listTasks(String status) {
        requireRead();
        LambdaQueryWrapper<SysAgentOsTask> q = new LambdaQueryWrapper<SysAgentOsTask>()
            .eq(SysAgentOsTask::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByDesc(SysAgentOsTask::getTaskId).last("limit 100");
        if (status != null && !status.isBlank()) q.eq(SysAgentOsTask::getStatus, status);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAgentOsTask t : taskMapper.selectList(q)) out.add(taskView(t));
        return out;
    }

    @Override
    public Map<String, Object> cancelTask(Long taskId) {
        requireWrite();
        SysAgentOsTask t = requireTask(taskId);
        if ("SUCCEEDED".equals(t.getStatus())) throw new ServiceException("[AGENT_CANCEL_FORBIDDEN] 已完成任务不可取消");
        t.setStatus("CANCELLED");
        t.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(t);
        return getTask(taskId);
    }

    @Override
    public Map<String, Object> resumeTask(Long taskId, boolean approved, String comment) {
        requireWrite();
        SysAgentOsTask t = requireTask(taskId);
        if (!"WAITING_HUMAN".equals(t.getStatus())) {
            throw new ServiceException("[AGENT_NOT_WAITING_HUMAN] 当前状态不可恢复");
        }
        SysAgentOsStep waiting = steps(taskId).stream()
            .filter(s -> "WAITING_HUMAN".equals(s.getStatus())).findFirst()
            .orElseThrow(() -> new ServiceException("[AGENT_NO_WAITING_STEP]"));
        if (!approved) {
            waiting.setStatus("FAILED");
            waiting.setError("human_rejected");
            waiting.setOutputJson(write(Map.of("approved", false, "comment", comment == null ? "" : comment)));
            waiting.setFinishedAt(LocalDateTime.now());
            touchStep(waiting);
            t.setStatus("FAILED");
            t.setEscalation("human_rejected");
            t.setUpdatedAt(LocalDateTime.now());
            taskMapper.updateById(t);
            return getTask(taskId);
        }
        Map<String, Object> inputs = inputs(t);
        inputs.put("approved", true);
        boolean budgetHold = "EXCEEDED".equals(t.getBudgetStatus());
        if (budgetHold) {
            // 人工确认后显式覆盖预算门禁，仍保留 degraded 标记与审计。
            t.setBudgetStatus("HUMAN_OVERRIDE");
            t.setDegraded(true);
            t.setDeadlineAt(LocalDateTime.now().plusNanos(t.getTimeBudgetMs() * 1_000_000L));
        }
        Map<String, Object> g = parse(t.getGraphJson());
        g.put("inputs", inputs);
        t.setGraphJson(write(g));
        if (budgetHold) {
            // 预算挂起不是人工确认步骤：人工覆盖预算后该步骤回到 PENDING 真正执行，不得伪造为已完成。
            waiting.setStatus("PENDING");
            waiting.setError(null);
            waiting.setStartedAt(null);
            waiting.setFinishedAt(null);
            touchStep(waiting);
        } else {
            waiting.setStatus("SUCCEEDED");
            waiting.setOutputJson(write(Map.of("approved", true, "comment", comment == null ? "" : comment)));
            waiting.setFinishedAt(LocalDateTime.now());
            touchStep(waiting);
        }
        t.setResultJson(null);
        t.setEscalation(null);
        t.setStatus("RUNNING");
        t.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(t);
        return executeTask(taskId);
    }

    @Override
    public Map<String, Object> replanTask(Long taskId, String reason) {
        requireWrite();
        SysAgentOsTask t = requireTask(taskId);
        if (!"FAILED".equals(t.getStatus())) throw new ServiceException("[AGENT_REPLAN_FORBIDDEN] 仅失败任务可重规划");
        if (t.getPlanVersion() >= 3) throw new ServiceException("[AGENT_REPLAN_LIMIT] 重规划次数已达上限，请人工接管");
        for (SysAgentOsStep s : steps(taskId)) {
            if ("FAILED".equals(s.getStatus())) {
                s.setStatus("PENDING");
                s.setAttempt(0);
                s.setError(null);
                s.setCritiqueJson(write(Map.of("replanned", true, "reason", reason == null ? "" : reason)));
                s.setStartedAt(null);
                s.setFinishedAt(null);
                s.setDurationMs(null);
                touchStep(s);
            }
        }
        t.setPlanVersion(t.getPlanVersion() + 1);
        t.setStatus("RUNNING");
        t.setEscalation(null);
        t.setResultJson(null);
        touch(t);
        return executeTask(taskId);
    }

    @Override
    public List<Map<String, Object>> trace(String correlationId) {
        requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        LambdaQueryWrapper<SysAgentOsTask> q = new LambdaQueryWrapper<SysAgentOsTask>()
            .eq(SysAgentOsTask::getTenantId, tenantId).orderByDesc(SysAgentOsTask::getTaskId).last("limit 50");
        if (correlationId != null && !correlationId.isBlank()) q.eq(SysAgentOsTask::getCorrelationId, correlationId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAgentOsTask t : taskMapper.selectList(q)) {
            Map<String, Object> m = taskView(t);
            List<Map<String, Object>> spans = new ArrayList<>();
            for (SysAgentOsStep s : steps(t.getTaskId())) {
                Map<String, Object> sp = new LinkedHashMap<>();
                sp.put("spanId", s.getSpanId());
                sp.put("stepKey", s.getStepKey());
                sp.put("action", s.getAction());
                sp.put("status", s.getStatus());
                sp.put("attempt", s.getAttempt());
                sp.put("durationMs", s.getDurationMs());
                sp.put("startedAt", s.getStartedAt());
                sp.put("finishedAt", s.getFinishedAt());
                sp.put("critique", parse(s.getCritiqueJson()));
                sp.put("error", s.getError());
                spans.add(sp);
            }
            m.put("spans", spans);
            out.add(m);
        }
        return out;
    }

    private boolean runStep(SysAgentOsTask t, SysAgentOsStep s, List<SysAgentOsStep> all, Map<String, Object> inputs) {
        LocalDateTime start = LocalDateTime.now();
        long t0 = System.nanoTime();
        s.setStatus("RUNNING");
        s.setAttempt(s.getAttempt() + 1);
        s.setSpanId(spanId());
        s.setStartedAt(start);
        s.setError(null);
        s.setBackoffMs(0L);
        touchStep(s);
        int tokens = estimateTokens(s.getAction());
        BigDecimal cost = estimateCost(s.getAction());
        try {
            if (Boolean.TRUE.equals(inputs.get("simulateFailure")) && "execute".equals(s.getAction())) {
                throw new IllegalStateException("simulated_tool_failure");
            }
            if (Boolean.TRUE.equals(inputs.get("simulateTimeout")) && "execute".equals(s.getAction())) {
                s.setTimeoutMs(1L);
                throw new IllegalStateException("step_timeout");
            }
            Map<String, Object> output = executeAction(t, s, all, inputs);
            Map<String, Object> critique = critique(s, output);
            s.setOutputJson(write(output));
            s.setCritiqueJson(write(critique));
            account(t, s, tokens, cost);
            boolean accepted = Boolean.TRUE.equals(critique.get("accepted"));
            s.setFinishedAt(LocalDateTime.now());
            s.setDurationMs((System.nanoTime() - t0) / 1_000_000);
            if (accepted) {
                s.setStatus("SUCCEEDED");
                touchStep(s);
                return true;
            }
            // Critic rejected: Supervisor re-plans the step; bounded plan versions prevent loops.
            if (t.getPlanVersion() >= 3) {
                s.setStatus("FAILED");
                s.setError("critic_rejected_replan_limit");
                touchStep(s);
                return false;
            }
            t.setPlanVersion(t.getPlanVersion() + 1);
            t.setUpdatedAt(LocalDateTime.now());
            taskMapper.updateById(t);
            s.setStatus("PENDING");
            s.setAttempt(0);
            s.setBackoffMs(0L);
            s.setFinishedAt(null);
            touchStep(s);
            return true;
        } catch (Exception e) {
            account(t, s, tokens, cost);
            s.setFinishedAt(LocalDateTime.now());
            s.setDurationMs((System.nanoTime() - t0) / 1_000_000);
            s.setError(e.getMessage());
            if (s.getAttempt() < s.getMaxAttempts()) {
                long backoff = Math.min(1000L, 100L << Math.max(0, s.getAttempt() - 1));
                s.setBackoffMs(backoff);
                s.setStatus("PENDING");
                touchStep(s);
                // 退避不再用 Thread.sleep 阻塞事务（会长时间占用数据库连接）；
                // 改为记录 backoffMs + finishedAt，由 nextReady/nextRetryAt 在下一次驱动时判定。
            } else {
                s.setStatus("FAILED");
                touchStep(s);
                recordDeadLetter(t, s, "RETRY_EXHAUSTED", s.getAttempt(), Map.of("error", String.valueOf(e.getMessage())));
            }
            return !"FAILED".equals(s.getStatus());
        }
    }

    private Map<String, Object> executeAction(SysAgentOsTask t, SysAgentOsStep s, List<SysAgentOsStep> all, Map<String, Object> inputs) {
        Map<String, Object> out = new LinkedHashMap<>();
        String action = s.getAction();
        out.put("step", s.getStepKey());
        out.put("action", action);
        out.put("taskId", t.getTaskId());
        // 步骤显式绑定真实能力码时，委派 Action 网关执行（Manifest/权限/Policy/风险/幂等/审计）。
        Map<String, Object> binding = actionBinding(inputs, s);
        if (binding != null) {
            return executeBoundAction(t, s, binding, inputs, out);
        }
        switch (action) {
            case "understand" -> {
                out.put("summary", t.getGoal().length() > 120 ? t.getGoal().substring(0, 120) : t.getGoal());
                out.put("confidence", 0.95);
            }
            case "classify", "route" -> {
                out.put("queue", switch (t.getTaskType()) {
                    case "approval" -> "approval-center";
                    case "contract" -> "legal-review";
                    case "ticket" -> "service-desk";
                    default -> "general";
                });
                out.put("confidence", 0.92);
            }
            case "extract" -> {
                out.put("fields", Map.of("goal", t.getGoal(), "taskType", t.getTaskType()));
                out.put("confidence", 0.9);
            }
            case "evaluate", "risk_review", "policy_check" -> {
                String g = t.getGoal();
                boolean high = g.contains("高额") || g.contains("违约") || g.contains("紧急");
                out.put("risk", high ? "HIGH" : "LOW");
                out.put("recommendation", high ? "manual_confirm" : "auto_approve");
                out.put("confidence", 0.86);
            }
            case "execute" -> {
                // 未绑定真实能力码时不得声称已执行：如实标记未落地，由 Critic/调用方决定是否升级人工。
                out.put("executed", false);
                out.put("executionMode", "unbound-no-action");
                out.put("requiresActionBinding", true);
                out.put("queue", "general");
                out.put("confidence", 0.9);
            }
            case "supervisor_review", "critic" -> {
                boolean upstreamOk = all.stream().filter(x -> !Objects.equals(x.getStepId(), s.getStepId()))
                    .filter(x -> !"PENDING".equals(x.getStatus()))
                    .allMatch(x -> "SUCCEEDED".equals(x.getStatus()));
                out.put("verdict", upstreamOk ? "PASS" : "FAIL");
                out.put("confidence", upstreamOk ? 0.93 : 0.2);
            }
            case "confirm" -> {
                if (!Boolean.TRUE.equals(inputs.get("approved"))) return out;
                out.put("approved", true);
                out.put("confidence", 0.99);
            }
            case "summarize" -> {
                List<String> done = all.stream().filter(x -> "SUCCEEDED".equals(x.getStatus())).map(SysAgentOsStep::getAction).toList();
                out.put("summary", "task " + t.getTaskId() + " completed " + done.size() + " steps");
                out.put("steps", done);
                out.put("confidence", 0.95);
            }
            default -> {
                out.put("result", "ok");
                out.put("confidence", 0.8);
            }
        }
        return out;
    }

    /** 读取步骤的真实能力码绑定：inputs.actionBindings[stepKey 或 action] = {actionCode, args, execute}。 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> actionBinding(Map<String, Object> inputs, SysAgentOsStep s) {
        Object raw = inputs == null ? null : inputs.get("actionBindings");
        if (!(raw instanceof Map<?, ?> m)) return null;
        Object byStep = m.get(s.getStepKey());
        Object byAction = m.get(s.getAction());
        Object v = byStep != null ? byStep : byAction;
        if (!(v instanceof Map<?, ?> bm)) return null;
        Object code = bm.get("actionCode") != null ? bm.get("actionCode") : bm.get("action");
        if (code == null || String.valueOf(code).isBlank()) return null;
        Map<String, Object> binding = new LinkedHashMap<>((Map<String, Object>) bm);
        binding.put("actionCode", String.valueOf(code));
        return binding;
    }

    /** 绑定步骤真实执行：统一走 Action 网关；网关拒绝按失败处理（进入重试/死信），不允许静默成功。 */
    private Map<String, Object> executeBoundAction(SysAgentOsTask t, SysAgentOsStep s, Map<String, Object> binding,
                                                   Map<String, Object> inputs, Map<String, Object> out) {
        if (actionGateway == null) {
            throw new ServiceException("[AGENT_GATEWAY_UNAVAILABLE] 步骤已绑定能力码但 Action 网关未装配: " + binding.get("actionCode"));
        }
        String code = String.valueOf(binding.get("actionCode"));
        Map<String, Object> args = new LinkedHashMap<>();
        if (binding.get("args") instanceof Map<?, ?> am) am.forEach((k, v) -> args.put(String.valueOf(k), v));
        boolean execute = Boolean.TRUE.equals(binding.get("execute"));
        String requestKey = "agent-os-" + t.getTaskId() + "-" + s.getStepKey() + "-a" + s.getAttempt();
        Map<String, Object> gw = actionGateway.invoke(code, null, args, requestKey,
            "agent-os:" + t.getTaskId(), true, null, !execute);
        String status = String.valueOf(gw == null ? "FAILED" : gw.get("status"));
        if ("FAILED".equals(status)) {
            throw new ServiceException("[AGENT_ACTION_DENIED] " + code + " -> "
                + (gw == null ? "empty" : gw.get("code") + ":" + gw.get("message")));
        }
        out.put("executionMode", "DRY_RUN".equals(status) ? "dry-run" : "execute");
        out.put("executed", !"DRY_RUN".equals(status));
        out.put("boundAction", code);
        out.put("gateway", gw);
        out.put("confidence", 0.93);
        return out;
    }

    private Map<String, Object> critique(SysAgentOsStep s, Map<String, Object> output) {
        Map<String, Object> c = new LinkedHashMap<>();
        double confidence = output.get("confidence") instanceof Number n ? n.doubleValue() : 0.0;
        boolean hasOutput = !output.isEmpty();
        boolean verdictOk = !"FAIL".equals(String.valueOf(output.getOrDefault("verdict", "PASS")));
        boolean accepted = hasOutput && confidence >= 0.7 && verdictOk;
        c.put("accepted", accepted);
        c.put("confidence", confidence);
        c.put("reason", accepted ? "ok" : !verdictOk ? "upstream_failed" : "low_confidence");
        return c;
    }

    private Map<String, Object> finishSuccess(SysAgentOsTask t, List<SysAgentOsStep> steps) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", "task " + t.getTaskId() + " succeeded");
        result.put("planVersion", t.getPlanVersion());
        result.put("steps", steps.size());
        result.put("actions", steps.stream().map(SysAgentOsStep::getAction).toList());
        t.setStatus("SUCCEEDED");
        t.setResultJson(write(result));
        t.setEscalation(null);
        touch(t);
        return getTask(t.getTaskId());
    }

    private List<SysAgentOsStep> plan(SysAgentOsTask t) {
        List<String[]> defs = switch (t.getTaskType()) {
            case "approval" -> List.of(new String[]{"classify", "识别与分类"}, new String[]{"policy_check", "策略校验"},
                new String[]{"supervisor_review", "主管复核"}, new String[]{"summarize", "结果汇总"});
            case "contract" -> List.of(new String[]{"extract", "条款抽取"}, new String[]{"risk_review", "风险审查"},
                new String[]{"critic", "质量校验"}, new String[]{"summarize", "审查汇总"});
            case "ticket" -> List.of(new String[]{"classify", "工单分类"}, new String[]{"route", "派单路由"},
                new String[]{"execute", "执行处置"}, new String[]{"critic", "结果校验"}, new String[]{"summarize", "结单汇总"});
            default -> List.of(new String[]{"understand", "目标理解"}, new String[]{"execute", "执行"},
                new String[]{"critic", "质量校验"}, new String[]{"summarize", "结果汇总"});
        };
        List<SysAgentOsStep> steps = new ArrayList<>();
        String prev = null;
        int i = 0;
        for (String[] d : defs) {
            i++;
            SysAgentOsStep s = new SysAgentOsStep();
            s.setTaskId(t.getTaskId());
            s.setTenantId(t.getTenantId());
            s.setStepKey("s" + i + "_" + d[0]);
            s.setTitle(d[1]);
            s.setAction(d[0]);
            s.setDependsOn(write(prev == null ? List.of() : List.of(prev)));
            s.setStatus("PENDING");
            s.setAttempt(0);
            s.setMaxAttempts(3);
            steps.add(s);
            prev = s.getStepKey();
        }
        return steps;
    }

    private void savePlan(SysAgentOsTask t, List<SysAgentOsStep> steps) {
        List<Map<String, Object>> graph = new ArrayList<>();
        for (SysAgentOsStep s : steps) {
            stepMapper.insert(s);
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("key", s.getStepKey());
            node.put("action", s.getAction());
            node.put("dependsOn", parseList(s.getDependsOn()));
            graph.add(node);
        }
        Map<String, Object> g = parse(t.getGraphJson());
        g.put("version", t.getPlanVersion());
        g.put("nodes", graph);
        t.setGraphJson(write(g));
        taskMapper.updateById(t);
    }

    private SysAgentOsStep nextReady(List<SysAgentOsStep> steps) {
        Map<String, String> byKey = new LinkedHashMap<>();
        for (SysAgentOsStep s : steps) byKey.put(s.getStepKey(), s.getStatus());
        LocalDateTime now = LocalDateTime.now();
        for (SysAgentOsStep s : steps) {
            if (!"PENDING".equals(s.getStatus())) continue;
            if (retryAt(s, now) != null) continue; // 退避窗口未到
            List<?> list = parseList(s.getDependsOn());
            boolean ok = list.stream().allMatch(d -> "SUCCEEDED".equals(byKey.get(String.valueOf(d))));
            if (ok) return s;
        }
        return null;
    }

    /** 仍在退避窗口内的 PENDING 步骤的最早可重试时间；没有则返回 null。 */
    private LocalDateTime nextRetryAt(List<SysAgentOsStep> steps) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime earliest = null;
        for (SysAgentOsStep s : steps) {
            if (!"PENDING".equals(s.getStatus())) continue;
            LocalDateTime at = retryAt(s, now);
            if (at != null && (earliest == null || at.isBefore(earliest))) earliest = at;
        }
        return earliest;
    }

    private LocalDateTime retryAt(SysAgentOsStep s, LocalDateTime now) {
        if (s.getAttempt() == null || s.getAttempt() <= 0) return null;
        if (s.getBackoffMs() == null || s.getBackoffMs() <= 0 || s.getFinishedAt() == null) return null;
        LocalDateTime at = s.getFinishedAt().plusNanos(s.getBackoffMs() * 1_000_000L);
        return at.isAfter(now) ? at : null;
    }

    private List<?> parseList(String json) {
        try {
            List<?> l = objectMapper.readValue(json, new TypeReference<List<Object>>() {});
            return l == null ? List.of() : l;
        } catch (Exception e) { return List.of(); }
    }

    private Map<String, Object> stepView(SysAgentOsStep s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stepId", s.getStepId());
        m.put("stepKey", s.getStepKey());
        m.put("title", s.getTitle());
        m.put("action", s.getAction());
        m.put("dependsOn", parseList(s.getDependsOn()));
        m.put("status", s.getStatus());
        m.put("attempt", s.getAttempt());
        m.put("maxAttempts", s.getMaxAttempts());
        m.put("output", parse(s.getOutputJson()));
        m.put("critique", parse(s.getCritiqueJson()));
        m.put("error", s.getError());
        m.put("spanId", s.getSpanId());
        m.put("durationMs", s.getDurationMs());
        m.put("startedAt", s.getStartedAt());
        m.put("finishedAt", s.getFinishedAt());
        m.put("backoffMs", s.getBackoffMs());
        m.put("nextAttemptAt", retryAt(s, LocalDateTime.now()));
        m.put("timeoutMs", s.getTimeoutMs());
        m.put("tokensUsed", s.getTokensUsed());
        m.put("costUsed", s.getCostUsed());
        return m;
    }

    private Map<String, Object> taskView(SysAgentOsTask t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("taskId", t.getTaskId());
        m.put("taskType", t.getTaskType());
        m.put("intent", t.getIntent());
        m.put("goal", t.getGoal());
        m.put("status", t.getStatus());
        m.put("planVersion", t.getPlanVersion());
        m.put("graph", parse(t.getGraphJson()));
        m.put("result", parse(t.getResultJson()));
        m.put("escalation", t.getEscalation());
        m.put("correlationId", t.getCorrelationId());
        m.put("createdAt", t.getCreatedAt());
        m.put("updatedAt", t.getUpdatedAt());
        m.put("budgetStatus", t.getBudgetStatus());
        m.put("degraded", t.getDegraded());
        m.put("budgets", Map.of("tokenBudget", t.getTokenBudget(), "tokensUsed", t.getTokensUsed(),
            "costBudget", t.getCostBudget(), "costUsed", t.getCostUsed(),
            "timeBudgetMs", t.getTimeBudgetMs(), "deadlineAt", t.getDeadlineAt() == null ? "" : t.getDeadlineAt().toString()));
        return m;
    }

    @Override
    public Map<String, Object> getBudget(Long taskId) {
        requireRead();
        SysAgentOsTask t = requireTask(taskId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("taskId", taskId);
        m.put("status", t.getStatus());
        m.put("budgetStatus", t.getBudgetStatus());
        m.put("degraded", t.getDegraded());
        m.put("tokenBudget", t.getTokenBudget());
        m.put("tokensUsed", t.getTokensUsed());
        m.put("tokensRemaining", Math.max(0, t.getTokenBudget() - t.getTokensUsed()));
        m.put("costBudget", t.getCostBudget());
        m.put("costUsed", t.getCostUsed());
        m.put("costRemaining", t.getCostBudget().subtract(t.getCostUsed()).max(BigDecimal.ZERO));
        m.put("timeBudgetMs", t.getTimeBudgetMs());
        m.put("deadlineAt", t.getDeadlineAt());
        m.put("startedAt", t.getStartedAt());
        List<Map<String, Object>> perStep = new ArrayList<>();
        for (SysAgentOsStep s : steps(taskId)) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("stepKey", s.getStepKey());
            x.put("status", s.getStatus());
            x.put("attempt", s.getAttempt());
            x.put("tokensUsed", s.getTokensUsed());
            x.put("costUsed", s.getCostUsed());
            x.put("backoffMs", s.getBackoffMs());
            x.put("timeoutMs", s.getTimeoutMs());
            perStep.add(x);
        }
        m.put("steps", perStep);
        return m;
    }

    @Override
    public List<Map<String, Object>> deadLetters(String status) {
        requireRead();
        LambdaQueryWrapper<SysAgentOsDeadLetter> q = new LambdaQueryWrapper<SysAgentOsDeadLetter>()
            .eq(SysAgentOsDeadLetter::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByDesc(SysAgentOsDeadLetter::getDeadId).last("limit 100");
        if (status != null && !status.isBlank()) q.eq(SysAgentOsDeadLetter::getStatus, status);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAgentOsDeadLetter d : deadLetterMapper.selectList(q)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deadId", d.getDeadId());
            m.put("taskId", d.getTaskId());
            m.put("stepId", d.getStepId());
            m.put("reason", d.getReason());
            m.put("attempts", d.getAttempts());
            m.put("payload", parse(d.getPayloadJson()));
            m.put("status", d.getStatus());
            m.put("createdAt", d.getCreatedAt());
            m.put("replayedAt", d.getReplayedAt());
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> replayDeadLetter(Long deadId) {
        requireWrite();
        SysAgentOsDeadLetter d = deadLetterMapper.selectOne(new LambdaQueryWrapper<SysAgentOsDeadLetter>()
            .eq(SysAgentOsDeadLetter::getDeadId, deadId)
            .eq(SysAgentOsDeadLetter::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (d == null) throw new ServiceException("[AGENT_DEAD_LETTER_NOT_FOUND]");
        if (!"OPEN".equals(d.getStatus())) throw new ServiceException("[AGENT_DEAD_LETTER_ALREADY_REPLAYED]");
        SysAgentOsTask t = requireTask(d.getTaskId());
        if ("SUCCEEDED".equals(t.getStatus())) throw new ServiceException("[AGENT_DEAD_LETTER_TASK_DONE]");
        for (SysAgentOsStep s : steps(t.getTaskId())) {
            if ("FAILED".equals(s.getStatus()) || (d.getStepId() != null && d.getStepId().equals(s.getStepId()))) {
                s.setStatus("PENDING");
                s.setAttempt(0);
                s.setError(null);
                s.setBackoffMs(0L);
                touchStep(s);
            }
        }
        // 死信重放：为预算型死信重新授予有限预算，并保留审计轨迹。
        t.setTokenBudget((int) Math.min(TOKEN_CAP, Math.max(t.getTokenBudget(), t.getTokensUsed() + 4000)));
        t.setCostBudget(t.getCostBudget().min(COST_CAP).max(t.getCostUsed().add(new BigDecimal("1"))).min(COST_CAP));
        t.setDeadlineAt(LocalDateTime.now().plusNanos(t.getTimeBudgetMs() * 1_000_000L));
        t.setBudgetStatus("OK");
        t.setDegraded(false);
        t.setEscalation(null);
        t.setResultJson(null);
        t.setStatus("RUNNING");
        t.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(t);
        d.setStatus("REPLAYED");
        d.setReplayedAt(LocalDateTime.now());
        deadLetterMapper.updateById(d);
        return executeTask(t.getTaskId());
    }

    private String budgetExceeded(SysAgentOsTask t) {
        if ("HUMAN_OVERRIDE".equals(t.getBudgetStatus())) return null;
        if (t.getTokensUsed() >= t.getTokenBudget()) return "TOKEN_BUDGET_EXCEEDED";
        if (t.getCostUsed().compareTo(t.getCostBudget()) >= 0) return "COST_BUDGET_EXCEEDED";
        if (t.getDeadlineAt() != null && LocalDateTime.now().isAfter(t.getDeadlineAt())) return "TIME_BUDGET_EXCEEDED";
        return null;
    }

    private void budgetFallback(SysAgentOsTask t, List<SysAgentOsStep> steps, String reason) {
        t.setStatus("WAITING_HUMAN");
        t.setBudgetStatus("EXCEEDED");
        t.setDegraded(true);
        t.setEscalation("budget_exceeded");
        t.setResultJson(write(Map.of("error", reason, "escalation", "human_review", "budgetStatus", "EXCEEDED",
            "tokensUsed", t.getTokensUsed(), "tokenBudget", t.getTokenBudget())));
        touch(t);
        SysAgentOsStep active = steps.stream().filter(s -> "PENDING".equals(s.getStatus()) || "FAILED".equals(s.getStatus()))
            .findFirst().orElse(null);
        // 预算挂起必须同步一个 WAITING_HUMAN 步骤，否则 /resume 会因找不到挂起点（AGENT_NO_WAITING_STEP）而无法恢复。
        if (active != null) {
            active.setStatus("WAITING_HUMAN");
            active.setError(null);
            touchStep(active);
        }
        recordDeadLetter(t, active, reason, active == null ? 0 : active.getAttempt(), Map.of("reason", reason));
    }

    private void account(SysAgentOsTask t, SysAgentOsStep s, int tokens, BigDecimal cost) {
        s.setTokensUsed((s.getTokensUsed() == null ? 0 : s.getTokensUsed()) + tokens);
        s.setCostUsed((s.getCostUsed() == null ? BigDecimal.ZERO : s.getCostUsed()).add(cost));
        t.setTokensUsed((t.getTokensUsed() == null ? 0 : t.getTokensUsed()) + tokens);
        t.setCostUsed((t.getCostUsed() == null ? BigDecimal.ZERO : t.getCostUsed()).add(cost));
        if (("HUMAN_OVERRIDE".equals(t.getBudgetStatus()) || "EXCEEDED".equals(t.getBudgetStatus()))) {
            touchStep(s);
            return;
        }
        double tokenRatio = (double) t.getTokensUsed() / Math.max(1, t.getTokenBudget());
        double costRatio = t.getCostUsed().doubleValue() / Math.max(0.0001, t.getCostBudget().doubleValue());
        t.setBudgetStatus(tokenRatio >= 1.0 || costRatio >= 1.0 ? "EXCEEDED" : (tokenRatio >= 0.8 || costRatio >= 0.8 ? "WARNING" : "OK"));
        touchStep(s);
        touch(t);
    }

    private void recordDeadLetter(SysAgentOsTask t, SysAgentOsStep s, String reason, int attempts, Map<String, Object> payload) {
        Long existing = deadLetterMapper.selectCount(new LambdaQueryWrapper<SysAgentOsDeadLetter>()
            .eq(SysAgentOsDeadLetter::getTenantId, t.getTenantId())
            .eq(SysAgentOsDeadLetter::getTaskId, t.getTaskId())
            .eq(SysAgentOsDeadLetter::getStatus, "OPEN")
            .eq(SysAgentOsDeadLetter::getReason, reason));
        if (existing != null && existing > 0) return;
        SysAgentOsDeadLetter d = new SysAgentOsDeadLetter();
        d.setTenantId(t.getTenantId());
        d.setTaskId(t.getTaskId());
        d.setStepId(s == null ? null : s.getStepId());
        d.setReason(reason);
        d.setAttempts(attempts);
        d.setPayloadJson(write(payload));
        d.setStatus("OPEN");
        d.setCreatedAt(LocalDateTime.now());
        deadLetterMapper.insert(d);
    }

    private int estimateTokens(String action) {
        return switch (action == null ? "" : action) {
            case "summarize" -> 600;
            case "risk_review", "policy_check", "supervisor_review" -> 800;
            case "extract", "critic", "evaluate" -> 700;
            default -> 400;
        };
    }

    private BigDecimal estimateCost(String action) {
        return BigDecimal.valueOf(estimateTokens(action)).divide(new BigDecimal("100000"), 4, java.math.RoundingMode.HALF_UP);
    }

    private int clampInt(Object v, int def, int min, int max) {
        try { return Math.max(min, Math.min(max, v == null ? def : Integer.parseInt(String.valueOf(v)))); }
        catch (Exception e) { return def; }
    }

    private BigDecimal clampDecimal(Object v, BigDecimal def, BigDecimal min, BigDecimal max) {
        try {
            BigDecimal d = v == null ? def : new BigDecimal(String.valueOf(v));
            return d.max(min).min(max);
        } catch (Exception e) { return def; }
    }

    private long clampLong(Object v, long def, long min, long max) {
        try { return Math.max(min, Math.min(max, v == null ? def : Long.parseLong(String.valueOf(v)))); }
        catch (Exception e) { return def; }
    }

    private String routeIntent(String taskType, String intent, String goal) {
        String src = (taskType == null ? "" : taskType) + " " + (intent == null ? "" : intent) + " " + goal;
        if (taskType != null && !taskType.isBlank()) {
            return switch (taskType.toLowerCase()) {
                case "approval", "contract", "ticket", "generic" -> taskType.toLowerCase();
                default -> "generic";
            };
        }
        if (src.contains("合同") || src.toLowerCase().contains("contract")) return "contract";
        if (src.contains("工单") || src.contains("报修") || src.toLowerCase().contains("ticket")) return "ticket";
        if (src.contains("审批") || src.contains("请假") || src.contains("报销") || src.contains("approval")) return "approval";
        return "generic";
    }

    private SysAgentOsTask requireTask(Long taskId) {
        if (taskId == null) throw new ServiceException("[AGENT_TASK_ID_REQUIRED]");
        SysAgentOsTask t = taskMapper.selectOne(new LambdaQueryWrapper<SysAgentOsTask>()
            .eq(SysAgentOsTask::getTaskId, taskId)
            .eq(SysAgentOsTask::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (t == null) throw new ServiceException("[AGENT_TASK_NOT_FOUND]");
        return t;
    }

    private List<SysAgentOsStep> steps(Long taskId) {
        return stepMapper.selectList(new LambdaQueryWrapper<SysAgentOsStep>()
            .eq(SysAgentOsStep::getTaskId, taskId)
            .eq(SysAgentOsStep::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByAsc(SysAgentOsStep::getStepId));
    }

    private Map<String, Object> inputs(SysAgentOsTask t) {
        Map<String, Object> g = parse(t.getGraphJson());
        Map<String, Object> out = new LinkedHashMap<>();
        if (g.get("inputs") instanceof Map<?, ?> m) m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    private void touch(SysAgentOsTask t) {
        t.setUpdatedAt(LocalDateTime.now());
        taskMapper.updateById(t);
    }

    private void touchStep(SysAgentOsStep s) {
        stepMapper.updateById(s);
    }

    private String spanId() {
        return "sp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }

    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, Object> m = objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
            return m == null ? new LinkedHashMap<>() : m;
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String write(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return "{}";
        }
    }

    private LoginUser requireRead() {
        return require("system:config:list");
    }

    private LoginUser requireWrite() {
        return require("system:config:edit");
    }

    private LoginUser require(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) throw new ServiceException("[AGENT_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[AGENT_FORBIDDEN] 缺少权限: " + permission);
        }
        TenantIsolationGuard.requireTenantId();
        return user;
    }
}