package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.*;
import org.flowengine.system.mapper.*;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.EvalOpsActionPort;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/** EvalOps 评测门禁 + 影子/灰度/自动回滚 + 自进化审批边界。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class EvalOpsActionService implements EvalOpsActionPort {
    /** 调度器生成的到期失败回归运行 traceRef 前缀：用于幂等判定与失败样本的 IN_REGRESSION 派生状态。 */
    public static final String REGRESSION_TRACE_PREFIX = "regression:overdue-24h:";
    /** 自进化提案内容最小安全扫描词（小写匹配）：触及安全策略/权限上限的提案直接拒绝。 */
    private static final List<String> SECURITY_POLICY_SCAN_TERMS = List.of(
        "securitypolicytouched", "security_policy", "securitypolicy", "policy_kernel", "policykernel",
        "permission_ceiling", "permissionceiling", "permission_limit", "permissionlimit",
        "max_permission", "maxpermission", "permission_upper", "permissionupper",
        "auth_bypass", "authbypass", "bypass_policy", "bypasspolicy", "skip_policy", "skippolicy",
        "disable_policy", "disablepolicy", "override_policy", "overridepolicy",
        "allow_all", "allowall", "grant_all", "grantall",
        "安全策略", "权限上限", "提权", "越权", "绕过权限", "绕过策略"
    );
    private final SysEvalSuiteMapper suiteMapper;
    private final SysEvalRunMapper runMapper;
    private final SysReleasePlanMapper releaseMapper;
    private final SysEvolutionProposalMapper proposalMapper;
    private final ObjectMapper objectMapper;
    /** 真实执行器：MODEL/PROMPT 类评测在 case 未自带 actual 时经模型网关真实调用并断言输出。 */
    @Autowired(required = false)
    private ModelGatewayActionPort modelGateway;
    @Autowired(required = false)
    private ActionGatewayActionPort actionGateway;
    void setModelGateway(ModelGatewayActionPort modelGateway) { this.modelGateway = modelGateway; }
    void setActionGateway(ActionGatewayActionPort actionGateway) { this.actionGateway = actionGateway; }

    /**
     * 自身代理引用：用于在独立事务（REQUIRES_NEW）中执行单个用例的 Action 网关调用。
     * 单测直接 new 本类时该字段为 null，调用处回退到 this（无事务语义），不影响既有断言。
     */
    @Autowired(required = false)
    @Lazy
    private EvalOpsActionService self;

    /**
     * 评测用例驱动 Action 网关必须与套件运行事务隔离。
     *
     * <p>本类类级 {@code @Transactional}，而 Action 网关方法同样以 REQUIRED 加入当前事务；
     * 网关抛出契约/拒绝类异常（如 ACTION_VERSION_NOT_FOUND）时，Spring 会把共享事务标记
     * rollback-only。executeSuite 在 action 分支 catch 该异常后继续落库 sys_eval_run，
     * 提交阶段即抛 {@code UnexpectedRollbackException}（HTTP 200 但 code=500，且 sys_eval_run 无记录）。
     * 因此单个用例的网关调用放独立事务（REQUIRES_NEW）：网关异常只回滚这条独立事务，
     * 评测 run 照常以结构化失败结果落库。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Map<String, Object> invokeActionInNewTransaction(String actionCode, String actionVersion,
                                                           Map<String, Object> args, String requestKey) {
        return actionGateway.invoke(actionCode, actionVersion, args, requestKey, "evalops", true, null, true);
    }

    /** self 为空（单测直接 new）时回退到 this，与 ActionGatewayActionService 的 self 约定一致。 */
    private Map<String, Object> invokeActionIsolated(String actionCode, String actionVersion,
                                                     Map<String, Object> args, String requestKey) {
        EvalOpsActionService proxy = self == null ? this : self;
        return proxy.invokeActionInNewTransaction(actionCode, actionVersion, args, requestKey);
    }

    @Override
    public Map<String, Object> registerSuite(Map<String, Object> body) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = str(body.get("code")), targetType = str(body.get("targetType"));
        if (code == null || code.isBlank()) throw new ServiceException("[EVAL_CODE_REQUIRED]");
        if (!List.of("MODEL", "PROMPT", "SKILL", "AGENT", "WORKFLOW").contains(targetType)) throw new ServiceException("[EVAL_TARGET_TYPE_INVALID]");
        if (!(body.get("cases") instanceof List<?> cases) || cases.isEmpty()) throw new ServiceException("[EVAL_CASES_REQUIRED]");
        SysEvalSuite s = suiteMapper.selectOne(new LambdaQueryWrapper<SysEvalSuite>()
            .eq(SysEvalSuite::getTenantId, tenantId).eq(SysEvalSuite::getCode, code).last("limit 1"));
        boolean create = s == null;
        if (create) { s = new SysEvalSuite(); s.setTenantId(tenantId); s.setCode(code); s.setCreatedAt(LocalDateTime.now()); }
        s.setName(str(body.get("name")) == null ? code : str(body.get("name")));
        s.setTargetType(targetType); s.setTargetVersion(str(body.get("targetVersion")));
        s.setCasesJson(write(cases));
        s.setGateThreshold(body.get("threshold") == null ? new BigDecimal("0.9") : new BigDecimal(String.valueOf(body.get("threshold"))));
        if (create) suiteMapper.insert(s); else suiteMapper.updateById(s);
        return suiteView(s);
    }

    @Override
    public Map<String, Object> runSuite(String code, String candidateVersion, String traceRef) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysEvalSuite s = suiteMapper.selectOne(new LambdaQueryWrapper<SysEvalSuite>()
            .eq(SysEvalSuite::getTenantId, tenantId).eq(SysEvalSuite::getCode, code).last("limit 1"));
        if (s == null) throw new ServiceException("[EVAL_SUITE_NOT_FOUND]");
        SysEvalRun r = executeSuite(s, code, candidateVersion == null ? s.getTargetVersion() : candidateVersion, traceRef, null, null);
        return runView(r);
    }

    /**
     * 真实执行一个评测套件并落库。绝不使用 expected 充当 actual：
     * 无 actual 且无法真实执行、或 actual 为空时一律判失败并写入原因码。
     */
    private SysEvalRun executeSuite(SysEvalSuite s, String code, String candidateVersion, String traceRef, Long replayOf,
                                    Map<String, Object> reportExtra) {
        List<Object> cases = parseList(s.getCasesJson());
        List<Map<String, Object>> failures = new ArrayList<>();
        boolean actionExecuted = false;
        int passed = 0, executed = 0, unexecuted = 0, missingActual = 0, suppliedActual = 0;
        for (Object o : cases) {
            Map<String, Object> c = o instanceof Map<?, ?> m ? cast(m) : Map.of();
            String expected = String.valueOf(c.getOrDefault("expected", ""));
            String actual = null;
            String reasonCode = null;
            String detail = null;
            if (c.containsKey("actual")) {
                if (c.get("actual") == null) {
                    reasonCode = "MISSING_ACTUAL";
                    detail = "case.actual 为 null，无法判定";
                    missingActual++;
                } else {
                    actual = String.valueOf(c.get("actual"));
                    suppliedActual++;
                }
            } else if (canExecute(c, s.getTargetType())) {
                executed++;
                try {
                    Map<String, Object> req = new LinkedHashMap<>();
                    req.put("capability", c.getOrDefault("capability", "chat"));
                    req.put("prompt", c.get("prompt") != null ? c.get("prompt") : c.get("input"));
                    if (c.get("agentCode") != null) req.put("agentCode", c.get("agentCode"));
                    if (c.get("sensitiveData") != null) req.put("sensitiveData", c.get("sensitiveData"));
                    // MODEL 类评测评测的是端点本身（上线前置门禁）：允许探测非 ACTIVE 的候选端点，
                    // 否则「端点需评测通过才 ACTIVE」与「评测需经 ACTIVE 端点路由」互为前置，无法冷启动。
                    if ("MODEL".equals(s.getTargetType())) {
                        String probeVersion = candidateVersion == null || candidateVersion.isBlank()
                            ? s.getTargetVersion() : candidateVersion;
                        if (probeVersion != null && !probeVersion.isBlank()) req.put("probeModel", probeVersion);
                    }
                    Map<String, Object> res = modelGateway.invoke(req);
                    actual = res == null || res.get("output") == null ? "" : String.valueOf(res.get("output"));
                } catch (Exception e) {
                    actual = "__EXECUTION_ERROR__:" + e.getMessage();
                    reasonCode = "EXECUTION_ERROR";
                    detail = e.getMessage();
                }
            } else if (canExecuteAction(c)) {
                executed++; actionExecuted = true;
                try {
                    Map<String, Object> args = c.get("args") instanceof Map<?, ?> m ? cast(m) : Map.of();
                    String reqKey = c.get("requestKey") == null ? "eval:" + code + ":" + c.getOrDefault("id", executed) : String.valueOf(c.get("requestKey"));
                    // 走独立事务边界：网关拒绝/契约异常只回滚该用例的独立事务，不得污染套件运行事务
                    Map<String, Object> res = invokeActionIsolated(String.valueOf(c.get("actionCode")),
                        str(c.get("actionVersion")), args, reqKey);
                    Object out = res == null ? null : (res.get("output") != null ? res.get("output") : res.get("result"));
                    actual = out == null ? write(res) : String.valueOf(out);
                } catch (Exception e) {
                    actual = "__EXECUTION_ERROR__:" + e.getMessage();
                    reasonCode = "EXECUTION_ERROR";
                    detail = e.getMessage();
                }
            } else {
                unexecuted++;
                boolean hasExecutableInput = c.get("prompt") != null || c.get("input") != null
                    || (c.get("actionCode") != null && !String.valueOf(c.get("actionCode")).isBlank());
                if (!hasExecutableInput) {
                    reasonCode = "MISSING_ACTUAL";
                    detail = "缺少 actual 且用例没有任何可执行输入";
                    missingActual++;
                } else {
                    reasonCode = "NOT_EXECUTABLE";
                    detail = "用例需要真实执行但当前执行器不可用 (targetType=" + s.getTargetType()
                        + ", modelGateway=" + (modelGateway != null) + ", actionGateway=" + (actionGateway != null) + ")";
                }
            }
            boolean ok = reasonCode == null && matches(c, expected, actual);
            if (ok) {
                passed++;
            } else {
                if (reasonCode == null) {
                    reasonCode = "ASSERTION_FAILED";
                    detail = "actual 与 expected 不匹配 (match=" + (c.get("match") == null ? "equals" : c.get("match")) + ")";
                }
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("caseId", c.getOrDefault("id", "case-" + (failures.size() + 1)));
                f.put("input", c.get("input")); f.put("expected", expected); f.put("actual", actual);
                f.put("reasonCode", reasonCode); f.put("detail", detail);
                f.put("status", "OPEN"); f.put("dueAt", LocalDateTime.now().plusHours(24).toString());
                failures.add(f);
            }
        }
        double score = cases.isEmpty() ? 0.0 : (double) passed / cases.size();
        BigDecimal sc = BigDecimal.valueOf(score).setScale(4, RoundingMode.HALF_UP);
        boolean gate = !cases.isEmpty() && score >= s.getGateThreshold().doubleValue();
        SysEvalRun r = new SysEvalRun();
        r.setTenantId(s.getTenantId()); r.setSuiteCode(code); r.setTargetType(s.getTargetType());
        r.setTargetVersion(candidateVersion == null ? s.getTargetVersion() : candidateVersion);
        r.setStatus(gate ? "PASSED" : "FAILED"); r.setScore(sc); r.setGatePassed(gate);
        String mode = actionExecuted ? "kernel_action_gateway_executor"
            : executed > 0 ? "kernel_model_gateway_executor"
            : unexecuted > 0 ? "unexecuted_missing_actual"
            : "supplied_actual_only";
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("total", cases.size()); report.put("passed", passed); report.put("failed", failures.size());
        report.put("threshold", s.getGateThreshold()); report.put("score", sc); report.put("executed", executed);
        report.put("unexecuted", unexecuted); report.put("missingActual", missingActual);
        report.put("suppliedActual", suppliedActual); report.put("executionMode", mode);
        if (reportExtra != null) report.putAll(reportExtra);
        r.setReportJson(write(report));
        r.setFailuresJson(write(failures)); r.setTraceRef(traceRef); r.setReplayOf(replayOf); r.setCreatedAt(LocalDateTime.now());
        runMapper.insert(r);
        return r;
    }

    @Override
    public Map<String, Object> replayRun(Long runId) {
        requireWrite();
        SysEvalRun old = requireRun(runId);
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysEvalSuite s = suiteMapper.selectOne(new LambdaQueryWrapper<SysEvalSuite>()
            .eq(SysEvalSuite::getTenantId, tenantId).eq(SysEvalSuite::getCode, old.getSuiteCode()).last("limit 1"));
        if (s == null) throw new ServiceException("[EVAL_SUITE_NOT_FOUND]");
        // 真实重跑评测套件（重新调用模型/动作执行器），而不是复制旧 run；注意这不是逐事件 trace 回放。
        SysEvalRun r = executeSuite(s, old.getSuiteCode(), old.getTargetVersion(), old.getTraceRef(), runId, null);
        String oldFingerprint = resultFingerprint(old), newFingerprint = resultFingerprint(r);
        List<String> diff = resultDiff(old, r);
        boolean reproducible = diff.isEmpty() && Objects.equals(oldFingerprint, newFingerprint);
        Map<String, Object> out = runView(r);
        out.put("replayOf", runId);
        out.put("reproducible", reproducible);
        out.put("baselineFingerprint", oldFingerprint);
        out.put("replayFingerprint", newFingerprint);
        out.put("diff", diff);
        // 如实标注语义：当前实现是 suite-rerun，traceRef 仅作来源标识保存，未消费 trace 事件。
        out.put("replayMode", "suite-rerun");
        out.put("traceConsumed", false);
        out.put("traceRefNote", "traceRef 仅作为来源引用保存，未按 trace 事件逐条回放；当前实现为按评测套件真实重跑");
        return out;
    }

    @Override
    public Map<String, Object> ciGate(String targetType, String targetVersion) {
        requireRead();
        return ciGateResult(targetType, targetVersion, null);
    }

    /**
     * 内部上线前置校验（按评测套件精确匹配）：调用方 approve/transition 已完成写权限校验。
     * 传 suiteCode 时只认可该评测套件产生的 run，防止拿别的套件/版本的 run 冒充通过。
     */
    public Map<String, Object> ciGate(String targetType, String targetVersion, String suiteCode) {
        return ciGateResult(targetType, targetVersion, suiteCode);
    }

    private Map<String, Object> ciGateResult(String targetType, String targetVersion, String suiteCode) {
        LambdaQueryWrapper<SysEvalRun> q = new LambdaQueryWrapper<SysEvalRun>()
            .eq(SysEvalRun::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysEvalRun::getTargetType, targetType).eq(SysEvalRun::getTargetVersion, targetVersion)
            .orderByDesc(SysEvalRun::getRunId);
        if (suiteCode != null && !suiteCode.isBlank()) q.eq(SysEvalRun::getSuiteCode, suiteCode);
        List<SysEvalRun> runs = runMapper.selectList(q);
        SysEvalRun latest = runs == null || runs.isEmpty() ? null : runs.get(0);
        boolean allowed = latest != null && Boolean.TRUE.equals(latest.getGatePassed()) && "PASSED".equals(latest.getStatus());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("targetType", targetType); out.put("targetVersion", targetVersion);
        if (suiteCode != null && !suiteCode.isBlank()) out.put("suiteCode", suiteCode);
        out.put("allowed", allowed); out.put("runId", latest == null ? null : latest.getRunId());
        out.put("reason", allowed ? "eval_gate_passed" : latest == null ? "no_eval_run" : "eval_gate_failed");
        // 如实标注：并非所有上线路径都已接线；流程发布仍未接门禁（见 gatePendingPaths）。
        out.put("allChangesRequireEval", false);
        out.put("evalGateReusable", true);
        out.put("gateWiredPaths", List.of("PromptSkill.approve", "DigitalEmployee.transition(activate)",
            "ModelGateway.registerEndpoint(ACTIVE)"));
        out.put("gatePendingPaths", List.of("D3WfAiOrchestration.publish"));
        out.put("gatePendingReason", "AI 编排流程发布当前由「仿真 + 人工复核 + 确认令牌」把关；接评测门禁需先有流程评测套件与 run 落库，"
            + "且不得破坏已验收的 D3-01-03 发布链路，故未接线");
        out.put("gateNote", "requireCiGate 可供其它上线路径复用；未接线前不得声称 100% 变更经评测");
        return out;
    }

    /**
     * 供其它上线写路径（如 ModelGateway.registerEndpoint、Workflow 发布）复用的门禁：
     * 门禁未通过直接抛 ServiceException，不落任何变更。
     */
    public Map<String, Object> requireCiGate(String targetType, String targetVersion, String suiteCode) {
        Map<String, Object> gate = ciGateResult(targetType, targetVersion, suiteCode);
        if (!Boolean.TRUE.equals(gate.get("allowed"))) {
            throw new ServiceException("[EVAL_CI_GATE_FAILED] 评测门禁未通过，不得上线: " + gate.get("reason"));
        }
        return gate;
    }

    /** 内部按 ID 取评测运行（租户隔离）：供 PromptSkill submitEval 回填真实 run 结果。 */
    public SysEvalRun findRunForGate(Long runId) {
        if (runId == null) return null;
        return runMapper.selectOne(new LambdaQueryWrapper<SysEvalRun>()
            .eq(SysEvalRun::getRunId, runId).eq(SysEvalRun::getTenantId, TenantIsolationGuard.requireTenantId()));
    }

    @Override
    public List<Map<String, Object>> failures(String status) {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        List<SysEvalRun> runs = runMapper.selectList(new LambdaQueryWrapper<SysEvalRun>()
            .eq(SysEvalRun::getTenantId, TenantIsolationGuard.requireTenantId()).orderByDesc(SysEvalRun::getRunId).last("limit 50"));
        Set<Long> regressionSourceIds = new HashSet<>();
        if (runs != null) {
            for (SysEvalRun r : runs) {
                if (r != null && r.getReplayOf() != null && r.getTraceRef() != null
                    && r.getTraceRef().startsWith(REGRESSION_TRACE_PREFIX)) regressionSourceIds.add(r.getReplayOf());
            }
        }
        if (runs == null) return out;
        for (SysEvalRun r : runs) {
            for (Object o : parseList(r.getFailuresJson())) {
                if (!(o instanceof Map<?, ?> m)) continue;
                Map<String, Object> f = cast(m);
                boolean overdue = isOverdue(f.get("dueAt"), now);
                String persistedStatus = String.valueOf(f.get("status"));
                // 不改写历史 failuresJson：到期失败样本一旦生成回归运行，读取时派生态 IN_REGRESSION。
                String effectiveStatus = "OPEN".equals(persistedStatus) && overdue && regressionSourceIds.contains(r.getRunId())
                    ? "IN_REGRESSION" : persistedStatus;
                if (status != null && !status.isBlank() && !status.equals(effectiveStatus)) continue;
                f.put("persistedStatus", persistedStatus);
                f.put("status", effectiveStatus);
                f.put("suiteCode", r.getSuiteCode()); f.put("runId", r.getRunId()); f.put("regressionWindowHours", 24);
                f.put("overdue", overdue);
                out.add(f);
            }
        }
        return out;
    }

    /**
     * 后台调度专用：对到期失败样本真实重跑源评测套件并落新 run（replay_of=源 run，traceRef 带回归前缀）。
     * 不依赖登录态；调用方 EvalFailureRegressionScheduler 已用 TenantHelper.ignore 做跨租户扫描。
     */
    public Map<String, Object> runOverdueRegression(SysEvalRun source) {
        if (source == null || source.getSuiteCode() == null || source.getTenantId() == null)
            return Map.of("started", false, "reason", "EVAL_SOURCE_INVALID");
        SysEvalSuite s = suiteMapper.selectOne(new LambdaQueryWrapper<SysEvalSuite>()
            .eq(SysEvalSuite::getTenantId, source.getTenantId())
            .eq(SysEvalSuite::getCode, source.getSuiteCode()).last("limit 1"));
        if (s == null) return Map.of("started", false, "reason", "EVAL_SUITE_NOT_FOUND");
        String traceRef = REGRESSION_TRACE_PREFIX + source.getRunId();
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("regressionTrigger", "failure_due_24h");
        extra.put("sourceRunId", source.getRunId());
        SysEvalRun r = executeSuite(s, source.getSuiteCode(), source.getTargetVersion(), traceRef, source.getRunId(), extra);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("started", true); out.put("runId", r.getRunId()); out.put("status", r.getStatus());
        out.put("gatePassed", r.getGatePassed()); out.put("traceRef", traceRef); out.put("replayOf", source.getRunId());
        return out;
    }

    @Override
    public Map<String, Object> simulate(List<Object> historicalEvents) {
        requireRead();
        List<Object> events = historicalEvents == null ? List.of() : historicalEvents;
        long t0 = System.nanoTime();
        Map<String, Object> first = replayEvents(events);
        Map<String, Object> second = replayEvents(events);
        long elapsedMs = Math.max(1, (System.nanoTime() - t0) / 1_000_000);
        boolean reproducible = Objects.equals(first.get("deterministicDigest"), second.get("deterministicDigest"))
            && Objects.equals(first.get("summary"), second.get("summary"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("events", events.size()); out.put("replayed", first.get("replayed"));
        out.put("deterministicDigest", first.get("deterministicDigest"));
        out.put("reproducible", reproducible); out.put("simulationTimeMs", elapsedMs);
        out.put("summary", first.get("summary")); out.put("outcomes", first.get("outcomes"));
        return out;
    }

    /** 逐条重放历史事件：结果由事件本身的状态/错误字段判定，无法判定按失败计，绝不默认成功。 */
    private Map<String, Object> replayEvents(List<Object> events) {
        int success = 0, failed = 0;
        List<Map<String, Object>> outcomes = new ArrayList<>();
        StringBuilder canonical = new StringBuilder();
        for (int i = 0; i < events.size(); i++) {
            Object raw = events.get(i);
            Map<String, Object> event = raw instanceof Map<?, ?> m ? cast(m) : Map.of("value", raw);
            String outcome = eventOutcome(event);
            boolean ok = "SUCCESS".equals(outcome);
            if (ok) success++; else failed++;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("index", i);
            row.put("type", event.getOrDefault("type", event.getOrDefault("action", "unknown")));
            row.put("outcome", outcome);
            if (!ok) row.put("reason", event.getOrDefault("error",
                event.getOrDefault("reason", "EVENT_FAILED_OR_UNCLASSIFIED")));
            outcomes.add(row);
            canonical.append(i).append(':').append(write(new TreeMap<>(event))).append(';');
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("success", success); summary.put("failed", failed);
        summary.put("result", failed == 0 ? "simulation_reproducible" : "simulation_with_failures");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("replayed", events.size()); out.put("deterministicDigest", sha256(canonical.toString()));
        out.put("summary", summary); out.put("outcomes", outcomes);
        return out;
    }

    private String eventOutcome(Map<String, Object> event) {
        Object status = event.get("status");
        if (status == null) status = event.get("result");
        if (status == null) status = event.get("outcome");
        if (status != null) {
            String s = String.valueOf(status).toUpperCase();
            if (List.of("FAILED", "ERROR", "REJECTED", "TIMEOUT", "FAIL", "FAILURE").contains(s)) return "FAILED";
            if (List.of("SUCCESS", "OK", "PASSED", "COMPLETED", "DONE").contains(s)) return "SUCCESS";
        }
        if (Boolean.FALSE.equals(event.get("success")) || Boolean.TRUE.equals(event.get("failed"))) return "FAILED";
        Object error = event.get("error");
        if (error != null && !String.valueOf(error).isBlank() && !"null".equals(String.valueOf(error))) return "FAILED";
        return "FAILED";
    }

    private boolean isOverdue(Object dueAt, LocalDateTime now) {
        if (dueAt == null) return false;
        try { return LocalDateTime.parse(String.valueOf(dueAt)).isBefore(now); }
        catch (Exception e) { return false; }
    }

    @Override
    public Map<String, Object> createRelease(Map<String, Object> body) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysReleasePlan p = new SysReleasePlan();
        p.setTenantId(tenantId); p.setTargetType(str(body.get("targetType"))); p.setTargetCode(str(body.get("targetCode")));
        p.setBaselineVersion(str(body.get("baselineVersion"))); p.setCandidateVersion(str(body.get("candidateVersion")));
        p.setStatus("SHADOW"); p.setShadowPercent(body.get("shadowPercent") == null ? 10 : Math.max(0, Math.min(100, Integer.parseInt(String.valueOf(body.get("shadowPercent"))))));
        p.setGrayPercent(body.get("grayPercent") == null ? 0 : Math.max(0, Math.min(100, Integer.parseInt(String.valueOf(body.get("grayPercent"))))));
        Map<String, Object> baseMetrics = new LinkedHashMap<>();
        if (body.get("baselineMetrics") instanceof Map<?, ?> m) baseMetrics.putAll(cast(m));
        else { baseMetrics.put("errorRate", 0.01); baseMetrics.put("successRate", 0.99); }
        Map<String, Object> candMetrics = new LinkedHashMap<>();
        if (body.get("candidateMetrics") instanceof Map<?, ?> m) candMetrics.putAll(cast(m));
        else { candMetrics.put("errorRate", 0.01); candMetrics.put("successRate", 0.99); }
        if (Boolean.TRUE.equals(body.get("rollbackRequested"))) candMetrics.put("rollbackRequested", true);
        p.setBaselineMetrics(write(baseMetrics));
        p.setCandidateMetrics(write(candMetrics));
        p.setAutoRollbackThreshold(body.get("autoRollbackThreshold") == null ? new BigDecimal("0.1") : new BigDecimal(String.valueOf(body.get("autoRollbackThreshold"))));
        p.setRollbackDueAt(LocalDateTime.now().plusMinutes(5));
        LocalDateTime now = LocalDateTime.now(); p.setCreatedAt(now); p.setUpdatedAt(now);
        releaseMapper.insert(p);
        return releaseView(p);
    }

    @Override
    public Map<String, Object> advanceRelease(Long planId, String action) {
        requireWrite();
        SysReleasePlan p = requirePlan(planId);
        switch (action == null ? "" : action) {
            case "gray" -> { if (!"SHADOW".equals(p.getStatus()) && !"GRAY".equals(p.getStatus())) throw new ServiceException("[REL_STATE_INVALID]"); p.setStatus("GRAY"); p.setGrayPercent(50); }
            case "release" -> { if (!"GRAY".equals(p.getStatus())) throw new ServiceException("[REL_STATE_INVALID]"); p.setStatus("RELEASED"); p.setGrayPercent(100); }
            case "rollback" -> { p.setStatus("ROLLED_BACK"); p.setRolledBackReason("manual_rollback"); }
            default -> throw new ServiceException("[REL_ACTION_UNSUPPORTED]");
        }
        p.setUpdatedAt(LocalDateTime.now()); releaseMapper.updateById(p);
        return releaseView(p);
    }

    @Override
    public Map<String, Object> reportMetrics(Long planId, Map<String, Object> candidateMetrics) {
        requireWrite();
        SysReleasePlan p = requirePlan(planId);
        if (!"SHADOW".equals(p.getStatus()) && !"GRAY".equals(p.getStatus())) return releaseView(p);
        LocalDateTime now = LocalDateTime.now();
        if (candidateMetrics != null) {
            Map<String, Object> reported = new LinkedHashMap<>(candidateMetrics);
            // 服务端落库标记：用于调度器区分“已上报健康指标”和“到期仍未上报指标”。
            reported.put("_reportedAt", now.toString());
            p.setCandidateMetrics(write(reported));
        }
        Map<String, Object> base = parse(p.getBaselineMetrics()), cand = parse(p.getCandidateMetrics());
        double baseErr = num(base.get("errorRate"), 0.0), candErr = num(cand.get("errorRate"), 0.0);
        double baseSucc = num(base.get("successRate"), 1.0), candSucc = num(cand.get("successRate"), 0.0);
        double threshold = p.getAutoRollbackThreshold() == null ? 0.1 : p.getAutoRollbackThreshold().doubleValue();
        boolean hasMetricValues = cand.get("errorRate") != null || cand.get("successRate") != null;
        boolean abnormal = hasMetricValues && (candErr > baseErr + threshold || candSucc < baseSucc - threshold);
        boolean explicit = Boolean.TRUE.equals(cand.get("rollbackRequested"));
        if (abnormal || explicit) {
            p.setStatus("ROLLED_BACK");
            p.setRolledBackReason(abnormal ? "auto_rollback_metric_regression" : "rollback_requested_explicit");
            p.setRollbackDueAt(now);
        }
        p.setUpdatedAt(now); releaseMapper.updateById(p);
        Map<String, Object> out = releaseView(p);
        LocalDateTime due = p.getRollbackDueAt();
        // 由真实 rollbackDueAt 计算，不再硬编码 true。
        out.put("autoRollbackDeadlineWithin5Min", due != null && !due.isAfter(now.plusMinutes(5)));
        out.put("rollbackDeadlineSecondsRemaining", due == null ? null : Duration.between(now, due).getSeconds());
        out.put("autoRollbackExecuted", "ROLLED_BACK".equals(p.getStatus()));
        return out;
    }

    @Override
    public Map<String, Object> routeTraffic(Long planId, String subjectKey) {
        requireRead();
        SysReleasePlan p = requirePlan(planId);
        int bucket = Math.floorMod((subjectKey == null ? String.valueOf(planId) : subjectKey).hashCode(), 100);
        String version = p.getBaselineVersion(), cohort = "baseline";
        if ("RELEASED".equals(p.getStatus())) { version = p.getCandidateVersion(); cohort = "candidate"; }
        else if ("GRAY".equals(p.getStatus()) && bucket < p.getGrayPercent()) { version = p.getCandidateVersion(); cohort = "gray_candidate"; }
        else if ("SHADOW".equals(p.getStatus())) cohort = "shadow_observed_baseline";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", planId); out.put("status", p.getStatus()); out.put("bucket", bucket);
        out.put("cohort", cohort); out.put("version", version);
        out.put("candidateShadowed", "SHADOW".equals(p.getStatus()));
        return out;
    }

    @Override
    public Map<String, Object> proposeEvolution(Map<String, Object> body) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String targetType = str(body.get("targetType")), targetCode = str(body.get("targetCode"));
        String proposalJson = write(body.get("proposal") == null ? Map.of() : body.get("proposal"));
        // 不只依赖调用方自报 securityPolicyTouched：对提案内容做最小安全扫描，触及安全策略/权限上限直接拒绝。
        boolean security = Boolean.TRUE.equals(body.get("securityPolicyTouched"))
            || List.of("SECURITY", "POLICY", "POLICY_KERNEL", "RBAC").contains(targetType == null ? "" : targetType.toUpperCase())
            || touchesSecurityPolicy(proposalJson);
        Long evalRunId = body.get("evalRunId") == null ? null : Long.valueOf(String.valueOf(body.get("evalRunId")));
        SysEvolutionProposal p = new SysEvolutionProposal();
        p.setTenantId(tenantId); p.setTargetType(targetType); p.setTargetCode(targetCode);
        p.setProposalJson(proposalJson);
        p.setEvalRunId(evalRunId); p.setSecurityPolicyTouched(security);
        if (security) { p.setStatus("REJECTED"); p.setRejectReason("security_policy_immutable"); }
        else if (evalRunId == null) { p.setStatus("REJECTED"); p.setRejectReason("eval_required"); }
        else {
            SysEvalRun run = runMapper.selectOne(new LambdaQueryWrapper<SysEvalRun>()
                .eq(SysEvalRun::getRunId, evalRunId).eq(SysEvalRun::getTenantId, tenantId));
            if (run == null || !Boolean.TRUE.equals(run.getGatePassed())) { p.setStatus("REJECTED"); p.setRejectReason("eval_gate_not_passed"); }
            else p.setStatus("PENDING");
        }
        p.setCreatedAt(LocalDateTime.now()); p.setUpdatedAt(LocalDateTime.now());
        proposalMapper.insert(p);
        Map<String, Object> out = proposalView(p); out.put("proposedBy", u.getUserId());
        return out;
    }

    @Override
    public Map<String, Object> approveEvolution(Long proposalId, boolean approved) {
        LoginUser u = requireWrite();
        SysEvolutionProposal p = proposalMapper.selectOne(new LambdaQueryWrapper<SysEvolutionProposal>()
            .eq(SysEvolutionProposal::getProposalId, proposalId).eq(SysEvolutionProposal::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (p == null) throw new ServiceException("[EVO_NOT_FOUND]");
        if (Boolean.TRUE.equals(p.getSecurityPolicyTouched()) || touchesSecurityPolicy(p.getProposalJson())) {
            p.setSecurityPolicyTouched(true);
            p.setStatus("REJECTED"); p.setRejectReason("security_policy_immutable");
            p.setUpdatedAt(LocalDateTime.now()); proposalMapper.updateById(p); return proposalView(p);
        }
        if (!"PENDING".equals(p.getStatus())) return proposalView(p);
        if (!approved) { p.setStatus("REJECTED"); p.setRejectReason("human_rejected"); }
        else {
            SysEvalRun run = runMapper.selectOne(new LambdaQueryWrapper<SysEvalRun>().eq(SysEvalRun::getRunId, p.getEvalRunId()));
            if (run == null || !Boolean.TRUE.equals(run.getGatePassed())) { p.setStatus("REJECTED"); p.setRejectReason("eval_gate_not_passed"); }
            else { p.setStatus("APPROVED"); p.setApprover(u.getUserId()); }
        }
        p.setUpdatedAt(LocalDateTime.now()); proposalMapper.updateById(p);
        return proposalView(p);
    }

    private SysEvalRun requireRun(Long id) {
        SysEvalRun r = runMapper.selectOne(new LambdaQueryWrapper<SysEvalRun>().eq(SysEvalRun::getRunId, id).eq(SysEvalRun::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (r == null) throw new ServiceException("[EVAL_RUN_NOT_FOUND]");
        return r;
    }
    private SysReleasePlan requirePlan(Long id) {
        SysReleasePlan p = releaseMapper.selectOne(new LambdaQueryWrapper<SysReleasePlan>().eq(SysReleasePlan::getPlanId, id).eq(SysReleasePlan::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (p == null) throw new ServiceException("[REL_PLAN_NOT_FOUND]");
        return p;
    }
    private Map<String, Object> suiteView(SysEvalSuite s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", s.getCode()); m.put("name", s.getName()); m.put("targetType", s.getTargetType()); m.put("targetVersion", s.getTargetVersion());
        m.put("cases", parseList(s.getCasesJson()).size()); m.put("threshold", s.getGateThreshold());
        return m;
    }
    private Map<String, Object> runView(SysEvalRun r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("runId", r.getRunId()); m.put("suiteCode", r.getSuiteCode()); m.put("targetType", r.getTargetType());
        m.put("targetVersion", r.getTargetVersion()); m.put("status", r.getStatus()); m.put("score", r.getScore());
        m.put("gatePassed", r.getGatePassed()); m.put("report", parse(r.getReportJson())); m.put("failures", parseList(r.getFailuresJson()));
        m.put("traceRef", r.getTraceRef()); m.put("replayOf", r.getReplayOf()); m.put("reproducibleDigest", sha256(r.getSuiteCode() + "|" + r.getStatus() + "|" + r.getScore()));
        return m;
    }
    private Map<String, Object> releaseView(SysReleasePlan p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("planId", p.getPlanId()); m.put("targetType", p.getTargetType()); m.put("targetCode", p.getTargetCode());
        m.put("baselineVersion", p.getBaselineVersion()); m.put("candidateVersion", p.getCandidateVersion());
        m.put("status", p.getStatus()); m.put("shadowPercent", p.getShadowPercent()); m.put("grayPercent", p.getGrayPercent());
        m.put("baselineMetrics", publicMetrics(parse(p.getBaselineMetrics())));
        m.put("candidateMetrics", publicMetrics(parse(p.getCandidateMetrics())));
        m.put("autoRollbackThreshold", p.getAutoRollbackThreshold()); m.put("rolledBackReason", p.getRolledBackReason());
        m.put("rollbackDueAt", p.getRollbackDueAt());
        return m;
    }
    /** 对外隐藏服务端内部指标元数据（_reportedAt/_windowEvaluatedAt 等），内部仍原样落库。 */
    private Map<String, Object> publicMetrics(Map<String, Object> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            if (e.getKey() != null && !e.getKey().startsWith("_")) out.put(e.getKey(), e.getValue());
        }
        return out;
    }
    /** 自进化提案内容最小安全扫描：命中安全策略/权限上限相关词即视为触及安全边界。 */
    private boolean touchesSecurityPolicy(String proposalJson) {
        if (proposalJson == null || proposalJson.isBlank()) return false;
        String lower = proposalJson.toLowerCase(Locale.ROOT);
        for (String term : SECURITY_POLICY_SCAN_TERMS) {
            if (lower.contains(term)) return true;
        }
        return false;
    }
    private Map<String, Object> proposalView(SysEvolutionProposal p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("proposalId", p.getProposalId()); m.put("targetType", p.getTargetType()); m.put("targetCode", p.getTargetCode());
        m.put("evalRunId", p.getEvalRunId()); m.put("securityPolicyTouched", p.getSecurityPolicyTouched());
        m.put("status", p.getStatus()); m.put("approver", p.getApprover()); m.put("rejectReason", p.getRejectReason());
        return m;
    }
    /** 结果指纹：只取状态/分数/门禁/通过失败数/失败样本实际值等语义结果，不含 runId、时间戳等易变字段。 */
    private String resultFingerprint(SysEvalRun r) {
        Map<String, Object> report = parse(r.getReportJson());
        return sha256(r.getSuiteCode() + "|" + r.getTargetType() + "|" + r.getTargetVersion()
            + "|" + r.getStatus() + "|" + normalizeScore(r.getScore()) + "|" + r.getGatePassed()
            + "|" + report.get("total") + "|" + report.get("passed") + "|" + report.get("failed")
            + "|" + failureSignatures(r));
    }

    private List<String> resultDiff(SysEvalRun oldRun, SysEvalRun newRun) {
        List<String> diff = new ArrayList<>();
        if (!Objects.equals(oldRun.getStatus(), newRun.getStatus()))
            diff.add("status: " + oldRun.getStatus() + " -> " + newRun.getStatus());
        if (!scoreEquals(oldRun.getScore(), newRun.getScore()))
            diff.add("score: " + oldRun.getScore() + " -> " + newRun.getScore());
        if (!Objects.equals(oldRun.getGatePassed(), newRun.getGatePassed()))
            diff.add("gatePassed: " + oldRun.getGatePassed() + " -> " + newRun.getGatePassed());
        Map<String, Object> oldReport = parse(oldRun.getReportJson()), newReport = parse(newRun.getReportJson());
        for (String k : List.of("total", "passed", "failed")) {
            if (!Objects.equals(String.valueOf(oldReport.get(k)), String.valueOf(newReport.get(k))))
                diff.add(k + ": " + oldReport.get(k) + " -> " + newReport.get(k));
        }
        List<String> oldFailures = failureSignatures(oldRun), newFailures = failureSignatures(newRun);
        if (!oldFailures.equals(newFailures))
            diff.add("failures: " + oldFailures + " -> " + newFailures);
        return diff;
    }

    private List<String> failureSignatures(SysEvalRun r) {
        List<String> sig = new ArrayList<>();
        for (Object o : parseList(r.getFailuresJson())) {
            if (!(o instanceof Map<?, ?> m)) continue;
            Map<String, Object> f = cast(m);
            sig.add(String.valueOf(f.get("caseId")) + "=" + String.valueOf(f.get("actual")));
        }
        Collections.sort(sig);
        return sig;
    }

    private boolean scoreEquals(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) return a == b;
        return a.compareTo(b) == 0;
    }

    private String normalizeScore(BigDecimal score) {
        return score == null ? "null" : score.stripTrailingZeros().toPlainString();
    }

    private boolean canExecuteAction(Map<String, Object> c) {
        return actionGateway != null && c.get("actionCode") != null && String.valueOf(c.get("actionCode")).isBlank() == false;
    }
    private boolean canExecute(Map<String, Object> c, String targetType) {
        if (modelGateway == null) return false;
        if (!List.of("MODEL", "PROMPT").contains(targetType)) return false;
        return c.get("prompt") != null || c.get("input") != null;
    }
    private boolean matches(Map<String, Object> c, String expected, String actual) {
        if (actual == null) return false;
        String mode = c.get("match") == null ? "equals" : String.valueOf(c.get("match"));
        if (actual.startsWith("__EXECUTION_ERROR__:")) return false;
        return switch (mode) {
            case "contains" -> actual.contains(expected);
            case "notEmpty" -> !actual.isBlank();
            case "regex" -> { try { yield java.util.regex.Pattern.compile(expected).matcher(actual).find(); } catch (Exception e) { yield false; } }
            default -> expected.equals(actual);
        };
    }
    private double num(Object o, double d) { try { return o == null ? d : Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return d; } }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    @SuppressWarnings("unchecked") private Map<String, Object> cast(Map<?, ?> m) { return (Map<String, Object>) m; }
    private Map<String, Object> parse(String json) { if (json == null || json.isBlank()) return new LinkedHashMap<>(); try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); } catch (Exception e) { return new LinkedHashMap<>(); } }
    private List<Object> parseList(String json) { if (json == null || json.isBlank()) return new ArrayList<>(); try { return objectMapper.readValue(json, new TypeReference<ArrayList<Object>>() {}); } catch (Exception e) { return new ArrayList<>(); } }
    private String write(Object o) { try { return objectMapper.writeValueAsString(o); } catch (Exception e) { return "{}"; } }
    private String sha256(String s) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); } catch (Exception e) { return "0"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) { LoginUser u = LoginHelper.getLoginUser(); if (u == null || u.getUserId() == null) throw new ServiceException("[EVAL_FORBIDDEN] 未登录"); if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p))) throw new ServiceException("[EVAL_FORBIDDEN] 缺少权限: " + p); TenantIsolationGuard.requireTenantId(); return u; }
}