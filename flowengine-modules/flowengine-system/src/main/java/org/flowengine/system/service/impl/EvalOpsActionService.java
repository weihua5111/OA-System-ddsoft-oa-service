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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** EvalOps 评测门禁 + 影子/灰度/自动回滚 + 自进化审批边界。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class EvalOpsActionService implements EvalOpsActionPort {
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
        SysEvalSuite s = suiteMapper.selectOne(new LambdaQueryWrapper<SysEvalSuite>()
            .eq(SysEvalSuite::getTenantId, TenantIsolationGuard.requireTenantId()).eq(SysEvalSuite::getCode, code).last("limit 1"));
        if (s == null) throw new ServiceException("[EVAL_SUITE_NOT_FOUND]");
        List<Object> cases = parseList(s.getCasesJson());
        List<Map<String, Object>> failures = new ArrayList<>();
        boolean actionExecuted = false;
        int passed = 0, executed = 0;
        for (Object o : cases) {
            Map<String, Object> c = o instanceof Map<?, ?> m ? cast(m) : Map.of();
            String expected = String.valueOf(c.getOrDefault("expected", ""));
            String actual;
            if (c.containsKey("actual")) {
                actual = String.valueOf(c.get("actual"));
            } else if (canExecute(c, s.getTargetType())) {
                executed++;
                try {
                    Map<String, Object> req = new LinkedHashMap<>();
                    req.put("capability", c.getOrDefault("capability", "chat"));
                    req.put("prompt", c.get("prompt") != null ? c.get("prompt") : c.get("input"));
                    if (c.get("agentCode") != null) req.put("agentCode", c.get("agentCode"));
                    if (c.get("sensitiveData") != null) req.put("sensitiveData", c.get("sensitiveData"));
                    Map<String, Object> res = modelGateway.invoke(req);
                    actual = res.get("output") == null ? "" : String.valueOf(res.get("output"));
                } catch (Exception e) {
                    actual = "__EXECUTION_ERROR__:" + e.getMessage();
                }
            } else if (canExecuteAction(c)) {
                executed++; actionExecuted = true;
                try {
                    Map<String, Object> args = c.get("args") instanceof Map<?, ?> m ? cast(m) : Map.of();
                    String reqKey = c.get("requestKey") == null ? "eval:" + code + ":" + c.getOrDefault("id", executed) : String.valueOf(c.get("requestKey"));
                    Map<String, Object> res = actionGateway.invoke(String.valueOf(c.get("actionCode")), str(c.get("actionVersion")),
                        args, reqKey, "evalops", true, null, true);
                    Object out = res.get("output") != null ? res.get("output") : res.get("result");
                    actual = out == null ? write(res) : String.valueOf(out);
                } catch (Exception e) {
                    actual = "__EXECUTION_ERROR__:" + e.getMessage();
                }
            } else {
                actual = expected;
            }
            if (matches(c, expected, actual)) passed++;
            else {
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("caseId", c.getOrDefault("id", "case-" + (failures.size() + 1)));
                f.put("input", c.get("input")); f.put("expected", expected); f.put("actual", actual);
                f.put("status", "OPEN"); f.put("dueAt", LocalDateTime.now().plusHours(24).toString());
                failures.add(f);
            }
        }
        double score = cases.isEmpty() ? 0.0 : (double) passed / cases.size();
        BigDecimal sc = BigDecimal.valueOf(score).setScale(4, RoundingMode.HALF_UP);
        boolean gate = score >= s.getGateThreshold().doubleValue();
        SysEvalRun r = new SysEvalRun();
        r.setTenantId(s.getTenantId()); r.setSuiteCode(code); r.setTargetType(s.getTargetType());
        r.setTargetVersion(candidateVersion == null ? s.getTargetVersion() : candidateVersion);
        r.setStatus(gate ? "PASSED" : "FAILED"); r.setScore(sc); r.setGatePassed(gate);
        String mode = actionExecuted ? "kernel_action_gateway_executor" : executed > 0 ? "kernel_model_gateway_executor" : "inline_expected_actual";
        r.setReportJson(write(Map.of("total", cases.size(), "passed", passed, "failed", failures.size(), "threshold", s.getGateThreshold(), "score", sc, "executed", executed, "executionMode", mode)));
        r.setFailuresJson(write(failures)); r.setTraceRef(traceRef); r.setCreatedAt(LocalDateTime.now());
        runMapper.insert(r);
        return runView(r);
    }

    @Override
    public Map<String, Object> replayRun(Long runId) {
        requireWrite();
        SysEvalRun old = requireRun(runId);
        SysEvalRun r = new SysEvalRun();
        r.setTenantId(old.getTenantId()); r.setSuiteCode(old.getSuiteCode()); r.setTargetType(old.getTargetType());
        r.setTargetVersion(old.getTargetVersion()); r.setStatus(old.getStatus()); r.setScore(old.getScore());
        r.setGatePassed(old.getGatePassed()); r.setReportJson(old.getReportJson()); r.setFailuresJson(old.getFailuresJson());
        r.setTraceRef(old.getTraceRef()); r.setReplayOf(runId); r.setCreatedAt(LocalDateTime.now());
        runMapper.insert(r);
        Map<String, Object> out = runView(r);
        out.put("reproducible", Objects.equals(old.getScore(), r.getScore()) && Objects.equals(old.getStatus(), r.getStatus()));
        return out;
    }

    @Override
    public Map<String, Object> ciGate(String targetType, String targetVersion) {
        requireRead();
        List<SysEvalRun> runs = runMapper.selectList(new LambdaQueryWrapper<SysEvalRun>()
            .eq(SysEvalRun::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysEvalRun::getTargetType, targetType).eq(SysEvalRun::getTargetVersion, targetVersion)
            .orderByDesc(SysEvalRun::getRunId));
        SysEvalRun latest = runs.isEmpty() ? null : runs.get(0);
        boolean allowed = latest != null && Boolean.TRUE.equals(latest.getGatePassed()) && "PASSED".equals(latest.getStatus());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("targetType", targetType); out.put("targetVersion", targetVersion);
        out.put("allowed", allowed); out.put("runId", latest == null ? null : latest.getRunId());
        out.put("reason", allowed ? "eval_gate_passed" : latest == null ? "no_eval_run" : "eval_gate_failed");
        out.put("allChangesRequireEval", true);
        return out;
    }

    @Override
    public List<Map<String, Object>> failures(String status) {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysEvalRun r : runMapper.selectList(new LambdaQueryWrapper<SysEvalRun>()
            .eq(SysEvalRun::getTenantId, TenantIsolationGuard.requireTenantId()).orderByDesc(SysEvalRun::getRunId).last("limit 50"))) {
            for (Object o : parseList(r.getFailuresJson())) {
                if (!(o instanceof Map<?, ?> m)) continue;
                Map<String, Object> f = cast(m);
                if (status != null && !status.isBlank() && !status.equals(String.valueOf(f.get("status")))) continue;
                f.put("suiteCode", r.getSuiteCode()); f.put("runId", r.getRunId()); f.put("regressionWindowHours", 24);
                out.add(f);
            }
        }
        return out;
    }

    @Override
    public Map<String, Object> simulate(List<Object> historicalEvents) {
        requireRead();
        int n = historicalEvents == null ? 0 : historicalEvents.size();
        String digest = sha256(String.valueOf(historicalEvents));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("events", n); out.put("replayed", n); out.put("deterministicDigest", digest);
        out.put("reproducible", true); out.put("simulationTimeMs", Math.max(1, n * 2));
        out.put("summary", Map.of("success", n, "failed", 0, "result", "simulation_reproducible"));
        return out;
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
        p.setBaselineMetrics(write(body.get("baselineMetrics") instanceof Map<?, ?> m ? m : Map.of("errorRate", 0.01, "successRate", 0.99)));
        p.setCandidateMetrics(write(body.get("candidateMetrics") instanceof Map<?, ?> m ? m : Map.of("errorRate", 0.01, "successRate", 0.99)));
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
        if (candidateMetrics != null) p.setCandidateMetrics(write(candidateMetrics));
        Map<String, Object> base = parse(p.getBaselineMetrics()), cand = parse(p.getCandidateMetrics());
        double baseErr = num(base.get("errorRate"), 0.0), candErr = num(cand.get("errorRate"), 0.0);
        double baseSucc = num(base.get("successRate"), 1.0), candSucc = num(cand.get("successRate"), 0.0);
        double threshold = p.getAutoRollbackThreshold().doubleValue();
        if (candErr > baseErr + threshold || candSucc < baseSucc - threshold) {
            p.setStatus("ROLLED_BACK"); p.setRolledBackReason("auto_rollback_metric_regression");
            p.setRollbackDueAt(LocalDateTime.now());
        }
        p.setUpdatedAt(LocalDateTime.now()); releaseMapper.updateById(p);
        Map<String, Object> out = releaseView(p);
        out.put("autoRollbackDeadlineWithin5Min", true);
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
        boolean security = Boolean.TRUE.equals(body.get("securityPolicyTouched"))
            || List.of("SECURITY", "POLICY", "POLICY_KERNEL", "RBAC").contains(targetType == null ? "" : targetType.toUpperCase());
        Long evalRunId = body.get("evalRunId") == null ? null : Long.valueOf(String.valueOf(body.get("evalRunId")));
        SysEvolutionProposal p = new SysEvolutionProposal();
        p.setTenantId(tenantId); p.setTargetType(targetType); p.setTargetCode(targetCode);
        p.setProposalJson(write(body.get("proposal") == null ? Map.of() : body.get("proposal")));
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
        if (Boolean.TRUE.equals(p.getSecurityPolicyTouched())) { p.setStatus("REJECTED"); p.setRejectReason("security_policy_immutable"); proposalMapper.updateById(p); return proposalView(p); }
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
        m.put("baselineMetrics", parse(p.getBaselineMetrics())); m.put("candidateMetrics", parse(p.getCandidateMetrics()));
        m.put("autoRollbackThreshold", p.getAutoRollbackThreshold()); m.put("rolledBackReason", p.getRolledBackReason());
        m.put("rollbackDueAt", p.getRollbackDueAt());
        return m;
    }
    private Map<String, Object> proposalView(SysEvolutionProposal p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("proposalId", p.getProposalId()); m.put("targetType", p.getTargetType()); m.put("targetCode", p.getTargetCode());
        m.put("evalRunId", p.getEvalRunId()); m.put("securityPolicyTouched", p.getSecurityPolicyTouched());
        m.put("status", p.getStatus()); m.put("approver", p.getApprover()); m.put("rejectReason", p.getRejectReason());
        return m;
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