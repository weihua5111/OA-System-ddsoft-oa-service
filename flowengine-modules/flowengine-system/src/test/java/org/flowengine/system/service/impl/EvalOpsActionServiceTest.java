package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.domain.SysEvalSuite;
import org.flowengine.system.domain.SysEvolutionProposal;
import org.flowengine.system.domain.SysReleasePlan;
import org.flowengine.system.mapper.SysEvalRunMapper;
import org.flowengine.system.mapper.SysEvalSuiteMapper;
import org.flowengine.system.mapper.SysEvolutionProposalMapper;
import org.flowengine.system.mapper.SysReleasePlanMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-14 EvalOps 评测门禁、自动回滚、自进化审批边界。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class EvalOpsActionServiceTest {
    @Mock SysEvalSuiteMapper suiteMapper;
    @Mock SysEvalRunMapper runMapper;
    @Mock SysReleasePlanMapper releaseMapper;
    @Mock SysEvolutionProposalMapper proposalMapper;
    @Mock org.flowengine.system.service.ModelGatewayActionPort modelGateway;
    @Mock org.flowengine.system.service.ActionGatewayActionPort actionGateway;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private EvalOpsActionService service() {
        return new EvalOpsActionService(suiteMapper, runMapper, releaseMapper, proposalMapper, objectMapper);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    
    @Test
    void registerSuiteShouldRejectInvalidTargetAndPersistValid() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().registerSuite(Map.of(
                "code", "s1", "targetType", "UNKNOWN", "cases", List.of(Map.of("input", "q", "expected", "a")))));
            assertTrue(ex.getMessage().contains("EVAL_TARGET_TYPE_INVALID"));
            when(suiteMapper.selectOne(any())).thenReturn(null);
            Map<String, Object> out = service().registerSuite(Map.of(
                "code", "s1", "targetType", "MODEL", "targetVersion", "1.0.0",
                "cases", List.of(Map.of("id", "c1", "expected", "a", "actual", "a")), "threshold", 0.9));
            assertEquals("s1", out.get("code"));
            assertEquals(1, out.get("cases"));
            ArgumentCaptor<SysEvalSuite> cap = ArgumentCaptor.forClass(SysEvalSuite.class);
            verify(suiteMapper).insert(cap.capture());
            assertEquals("MODEL", cap.getValue().getTargetType());
            assertEquals(0, new BigDecimal("0.9").compareTo(cap.getValue().getGateThreshold()));
        }
    }

    @Test
    void runSuiteShouldScoreAndRegisterFailureWith24hRegressionWindow() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s1"); suite.setTargetType("MODEL");
            suite.setTargetVersion("1.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"c1\",\"expected\":\"a\",\"actual\":\"a\"},{\"id\":\"c2\",\"expected\":\"b\",\"actual\":\"c\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            Map<String, Object> out = service().runSuite("s1", "1.0.1", "trace-1");
            assertEquals("FAILED", out.get("status"));
            assertEquals(Boolean.FALSE, out.get("gatePassed"));
            assertEquals(0, new BigDecimal("0.5000").compareTo((BigDecimal) out.get("score")));
            List<?> failures = (List<?>) out.get("failures");
            assertEquals(1, failures.size());
            assertTrue(String.valueOf(((Map<?, ?>) failures.get(0)).get("dueAt")).length() >= 16);
            ArgumentCaptor<SysEvalRun> cap = ArgumentCaptor.forClass(SysEvalRun.class);
            verify(runMapper).insert(cap.capture());
            assertFalse(cap.getValue().getGatePassed());
            assertEquals("trace-1", cap.getValue().getTraceRef());
        }
    }

    @Test
    void runSuiteShouldExecuteModelCasesThroughKernelGatewayAndEvaluateMatchers() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s-model"); suite.setTargetType("MODEL");
            suite.setTargetVersion("2.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"c1\",\"input\":\"请假制度\",\"expected\":\"请假\",\"match\":\"contains\"},"
                + "{\"id\":\"c2\",\"prompt\":\"输出合规\",\"expected\":\"^\\\\[qwen.*合规$\",\"match\":\"regex\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            when(modelGateway.invoke(any())).thenAnswer(inv -> Map.of("output",
                String.valueOf(((Map<?, ?>) inv.getArgument(0)).get("prompt")).contains("合规") ? "[qwen-max] 输出合规" : "[qwen-max] 请假制度说明"));
            EvalOpsActionService svc = service();
            svc.setModelGateway(modelGateway);
            Map<String, Object> out = svc.runSuite("s-model", "2.0.1", "trace-2");
            assertEquals("PASSED", out.get("status"));
            Map<?, ?> report = (Map<?, ?>) out.get("report");
            assertEquals("kernel_model_gateway_executor", report.get("executionMode"));
            assertEquals(2, report.get("executed"));
            assertEquals(2, report.get("passed"));
            verify(modelGateway, org.mockito.Mockito.times(2)).invoke(any());
            // MODEL 类评测必须带 probeModel（候选版本），否则冷启动时无 ACTIVE 端点可路由
            org.mockito.ArgumentCaptor<Map<String, Object>> reqCap = org.mockito.ArgumentCaptor.forClass(Map.class);
            verify(modelGateway, org.mockito.Mockito.atLeastOnce()).invoke(reqCap.capture());
            assertEquals("2.0.1", reqCap.getValue().get("probeModel"));
        }
    }

    @Test
    void runSuiteShouldExecuteAgentCasesThroughActionGatewayWithDryRun() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s-agent"); suite.setTargetType("AGENT");
            suite.setTargetVersion("1.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"a1\",\"actionCode\":\"oa.leave.apply\",\"args\":{\"days\":2},\"expected\":\"leave\",\"match\":\"contains\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            when(actionGateway.invoke(eq("oa.leave.apply"), isNull(), any(), startsWith("eval:s-agent:"), eq("evalops"), eq(true), isNull(), eq(true)))
                .thenReturn(Map.of("output", "leave draft ok"));
            EvalOpsActionService svc = service();
            svc.setActionGateway(actionGateway);
            Map<String, Object> out = svc.runSuite("s-agent", "1.0.1", "trace-3");
            assertEquals("PASSED", out.get("status"));
            assertEquals("kernel_action_gateway_executor", ((Map<?, ?>) out.get("report")).get("executionMode"));
            verify(actionGateway).invoke(eq("oa.leave.apply"), isNull(), any(), startsWith("eval:s-agent:"), eq("evalops"), eq(true), isNull(), eq(true));
        }
    }

    /**
     * 回归（D1-12-02）：Action 网关拒绝/契约异常（如 ACTION_VERSION_NOT_FOUND）时，
     * executeSuite 捕获后必须以结构化失败结果落库 sys_eval_run（reasonCode=EXECUTION_ERROR + 明细），
     * 而不是让异常继续冒泡；事务隔离回归见 EvalOpsActionServiceTransactionTest。
     */
    @Test
    void runSuiteShouldRecordStructuredFailureWhenActionGatewayRejects() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s-reject"); suite.setTargetType("AGENT");
            suite.setTargetVersion("1.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"a1\",\"actionCode\":\"oa.leave.apply\",\"actionVersion\":\"9.9.9\","
                + "\"args\":{\"days\":2},\"expected\":\"leave\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            when(actionGateway.invoke(eq("oa.leave.apply"), eq("9.9.9"), any(), startsWith("eval:s-reject:"),
                eq("evalops"), eq(true), isNull(), eq(true)))
                .thenThrow(new ServiceException("[ACTION_VERSION_NOT_FOUND] 未找到版本: oa.leave.apply@9.9.9"));
            EvalOpsActionService svc = service();
            svc.setActionGateway(actionGateway);

            Map<String, Object> out = svc.runSuite("s-reject", "1.0.0", "trace-reject");
            assertEquals("FAILED", out.get("status"));
            assertEquals(Boolean.FALSE, out.get("gatePassed"));
            List<?> failures = (List<?>) out.get("failures");
            assertEquals(1, failures.size());
            Map<?, ?> f = (Map<?, ?>) failures.get(0);
            assertEquals("a1", f.get("caseId"));
            assertEquals("EXECUTION_ERROR", f.get("reasonCode"));
            assertTrue(String.valueOf(f.get("detail")).contains("ACTION_VERSION_NOT_FOUND"));
            assertTrue(String.valueOf(f.get("actual")).startsWith("__EXECUTION_ERROR__:"));
            // 失败用例必须随 run 落库，不被网关异常吞掉
            ArgumentCaptor<SysEvalRun> cap = ArgumentCaptor.forClass(SysEvalRun.class);
            verify(runMapper).insert(cap.capture());
            assertEquals("FAILED", cap.getValue().getStatus());
            assertTrue(cap.getValue().getFailuresJson().contains("ACTION_VERSION_NOT_FOUND"));
            Map<?, ?> report = (Map<?, ?>) out.get("report");
            assertEquals("kernel_action_gateway_executor", report.get("executionMode"));
            assertEquals(1, report.get("failed"));
        }
    }

    @Test
    void ciGateShouldBlockWithoutPassingRunAndAllowWithPassingRun() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(runMapper.selectList(any())).thenReturn(List.of());
            Map<String, Object> blocked = service().ciGate("MODEL", "1.0.0");
            assertEquals(Boolean.FALSE, blocked.get("allowed"));
            assertEquals("no_eval_run", blocked.get("reason"));
            SysEvalRun passed = new SysEvalRun();
            passed.setRunId(9L); passed.setStatus("PASSED"); passed.setGatePassed(true);
            when(runMapper.selectList(any())).thenReturn(List.of(passed));
            Map<String, Object> allowed = service().ciGate("MODEL", "1.0.0");
            assertEquals(Boolean.TRUE, allowed.get("allowed"));
            assertEquals(9L, allowed.get("runId"));
        }
    }

    @Test
    void releaseShouldAutoRollbackOnMetricRegressionAndRouteBaselineAfterRollback() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysReleasePlan plan = new SysReleasePlan();
            plan.setPlanId(7L); plan.setTenantId("000000"); plan.setTargetType("MODEL");
            plan.setBaselineVersion("1.0.0"); plan.setCandidateVersion("1.0.1"); plan.setStatus("GRAY");
            plan.setGrayPercent(50); plan.setAutoRollbackThreshold(new BigDecimal("0.1"));
            plan.setBaselineMetrics("{\"errorRate\":0.01,\"successRate\":0.99}");
            plan.setCandidateMetrics("{\"errorRate\":0.01,\"successRate\":0.99}");
            when(releaseMapper.selectOne(any())).thenReturn(plan);
            Map<String, Object> out = service().reportMetrics(7L, Map.of("errorRate", 0.5, "successRate", 0.5));
            assertEquals("ROLLED_BACK", out.get("status"));
            assertEquals("auto_rollback_metric_regression", out.get("rolledBackReason"));
            Map<String, Object> route = service().routeTraffic(7L, "user-1");
            assertEquals("baseline", route.get("cohort"));
            assertEquals("1.0.0", route.get("version"));
        }
    }

    @Test
    void evolutionShouldRejectSecurityPolicyAndRequireEvalPlusHumanApproval() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> sec = service().proposeEvolution(Map.of("targetType", "POLICY", "targetCode", "p1",
                "securityPolicyTouched", true, "evalRunId", 3L, "proposal", Map.of("change", "relax")));
            assertEquals("REJECTED", sec.get("status"));
            assertEquals("security_policy_immutable", sec.get("rejectReason"));
            verify(runMapper, never()).selectOne(any());

            Map<String, Object> noEval = service().proposeEvolution(Map.of("targetType", "PROMPT", "targetCode", "p1"));
            assertEquals("eval_required", noEval.get("rejectReason"));

            SysEvalRun passed = new SysEvalRun();
            passed.setTenantId("000000"); passed.setRunId(3L); passed.setGatePassed(true); passed.setStatus("PASSED");
            when(runMapper.selectOne(any())).thenReturn(passed);
            Map<String, Object> pending = service().proposeEvolution(Map.of("targetType", "PROMPT", "targetCode", "p1",
                "evalRunId", 3L, "proposal", Map.of("change", "tune")));
            assertEquals("PENDING", pending.get("status"));

            SysEvolutionProposal row = new SysEvolutionProposal();
            row.setProposalId(11L); row.setTenantId("000000"); row.setStatus("PENDING");
            row.setSecurityPolicyTouched(false); row.setEvalRunId(3L);
            when(proposalMapper.selectOne(any())).thenReturn(row);
            Map<String, Object> approved = service().approveEvolution(11L, true);
            assertEquals("APPROVED", approved.get("status"));
            assertEquals(1L, approved.get("approver"));
        }
    }

    @Test
    void runSuiteShouldFailCasesWithoutActualInsteadOfSelfProving() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s-no-actual"); suite.setTargetType("MODEL");
            suite.setTargetVersion("1.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"c1\",\"input\":\"q\",\"expected\":\"a\"},"
                + "{\"id\":\"c2\",\"expected\":\"a\"},"
                + "{\"id\":\"c3\",\"expected\":\"a\",\"actual\":null}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            Map<String, Object> out = service().runSuite("s-no-actual", "1.0.0", "trace-na");
            assertEquals("FAILED", out.get("status"));
            assertEquals(Boolean.FALSE, out.get("gatePassed"));
            assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) out.get("score")));
            List<?> failures = (List<?>) out.get("failures");
            assertEquals(3, failures.size());
            Map<String, String> reasonByCase = new java.util.LinkedHashMap<>();
            for (Object f : failures) {
                Map<?, ?> m = (Map<?, ?>) f;
                reasonByCase.put(String.valueOf(m.get("caseId")), String.valueOf(m.get("reasonCode")));
            }
            assertEquals("NOT_EXECUTABLE", reasonByCase.get("c1"));
            assertEquals("MISSING_ACTUAL", reasonByCase.get("c2"));
            assertEquals("MISSING_ACTUAL", reasonByCase.get("c3"));
            Map<?, ?> report = (Map<?, ?>) out.get("report");
            assertEquals(0, report.get("executed"));
            assertEquals(2, report.get("unexecuted"));
            assertEquals(2, report.get("missingActual"));
            assertEquals("unexecuted_missing_actual", report.get("executionMode"));
        }
    }

    @Test
    void replayRunShouldActuallyRerunAndReportReproducibleWhenResultMatches() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s-replay"); suite.setTargetType("MODEL");
            suite.setTargetVersion("1.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"c1\",\"input\":\"hi\",\"expected\":\"ok\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            SysEvalRun old = new SysEvalRun();
            old.setRunId(5L); old.setTenantId("000000"); old.setSuiteCode("s-replay"); old.setTargetType("MODEL");
            old.setTargetVersion("1.0.0"); old.setStatus("PASSED"); old.setScore(new BigDecimal("1.0000"));
            old.setGatePassed(true);
            old.setReportJson("{\"total\":1,\"passed\":1,\"failed\":0,\"executed\":1,\"score\":1.0}");
            old.setFailuresJson("[]"); old.setTraceRef("trace-r");
            when(runMapper.selectOne(any())).thenReturn(old);
            when(modelGateway.invoke(any())).thenReturn(Map.of("output", "ok"));
            EvalOpsActionService svc = service();
            svc.setModelGateway(modelGateway);
            Map<String, Object> out = svc.replayRun(5L);
            assertEquals(Boolean.TRUE, out.get("reproducible"));
            assertEquals(5L, out.get("replayOf"));
            assertEquals("PASSED", out.get("status"));
            assertEquals("suite-rerun", out.get("replayMode"));
            assertEquals(Boolean.FALSE, out.get("traceConsumed"));
            assertEquals(out.get("baselineFingerprint"), out.get("replayFingerprint"));
            assertTrue(((List<?>) out.get("diff")).isEmpty());
            verify(modelGateway).invoke(any());
            ArgumentCaptor<SysEvalRun> cap = ArgumentCaptor.forClass(SysEvalRun.class);
            verify(runMapper).insert(cap.capture());
            assertEquals(5L, cap.getValue().getReplayOf());
        }
    }

    @Test
    void replayRunShouldReportNotReproducibleWhenRerunResultChanges() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000"); suite.setCode("s-replay2"); suite.setTargetType("MODEL");
            suite.setTargetVersion("1.0.0"); suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"c1\",\"input\":\"hi\",\"expected\":\"ok\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);
            SysEvalRun old = new SysEvalRun();
            old.setRunId(6L); old.setTenantId("000000"); old.setSuiteCode("s-replay2"); old.setTargetType("MODEL");
            old.setTargetVersion("1.0.0"); old.setStatus("PASSED"); old.setScore(new BigDecimal("1.0000"));
            old.setGatePassed(true);
            old.setReportJson("{\"total\":1,\"passed\":1,\"failed\":0,\"executed\":1,\"score\":1.0}");
            old.setFailuresJson("[]"); old.setTraceRef("trace-r2");
            when(runMapper.selectOne(any())).thenReturn(old);
            when(modelGateway.invoke(any())).thenReturn(Map.of("output", "changed"));
            EvalOpsActionService svc = service();
            svc.setModelGateway(modelGateway);
            Map<String, Object> out = svc.replayRun(6L);
            assertEquals(Boolean.FALSE, out.get("reproducible"));
            assertEquals("FAILED", out.get("status"));
            assertFalse(((List<?>) out.get("diff")).isEmpty());
            assertFalse(String.valueOf(out.get("baselineFingerprint")).equals(String.valueOf(out.get("replayFingerprint"))));
        }
    }

    @Test
    void simulateShouldReplayEventsAndCountRealFailures() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            List<Object> events = List.<Object>of(
                Map.of("type", "eval.run", "status", "SUCCESS"),
                Map.of("type", "eval.run", "status", "FAILED", "error", "timeout"));
            Map<String, Object> out = service().simulate(events);
            assertEquals(2, out.get("events"));
            assertEquals(2, out.get("replayed"));
            Map<?, ?> summary = (Map<?, ?>) out.get("summary");
            assertEquals(1, summary.get("success"));
            assertEquals(1, summary.get("failed"));
            assertEquals(Boolean.TRUE, out.get("reproducible"));
        }
    }

    @Test
    void createAdvanceReportMetricsAndRollbackFullFlow() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(releaseMapper.insert(any(SysReleasePlan.class))).thenAnswer(inv -> {
                SysReleasePlan p = inv.getArgument(0);
                p.setPlanId(7L);
                return 1;
            });
            Map<String, Object> created = service().createRelease(Map.of(
                "targetType", "MODEL", "targetCode", "m1",
                "baselineVersion", "1.0.0", "candidateVersion", "1.0.1"));
            assertEquals("SHADOW", created.get("status"));
            assertEquals(7L, created.get("planId"));
            ArgumentCaptor<SysReleasePlan> cap = ArgumentCaptor.forClass(SysReleasePlan.class);
            verify(releaseMapper).insert(cap.capture());
            SysReleasePlan plan = cap.getValue();
            plan.setPlanId(7L);
            when(releaseMapper.selectOne(any())).thenReturn(plan);

            Map<String, Object> gray = service().advanceRelease(7L, "gray");
            assertEquals("GRAY", gray.get("status"));
            assertEquals(50, gray.get("grayPercent"));

            Map<String, Object> healthy = service().reportMetrics(7L, Map.of("errorRate", 0.02, "successRate", 0.98));
            assertEquals("GRAY", healthy.get("status"));
            assertEquals(Boolean.FALSE, healthy.get("autoRollbackExecuted"));
            // 内部上报标记落库但对外隐藏
            assertTrue(plan.getCandidateMetrics().contains("_reportedAt"));
            assertFalse(String.valueOf(((Map<?, ?>) healthy.get("candidateMetrics")).keySet()).contains("_reportedAt"));

            Map<String, Object> bad = service().reportMetrics(7L, Map.of("errorRate", 0.8, "successRate", 0.2));
            assertEquals("ROLLED_BACK", bad.get("status"));
            assertEquals("auto_rollback_metric_regression", bad.get("rolledBackReason"));
            assertEquals(Boolean.TRUE, bad.get("autoRollbackExecuted"));

            Map<String, Object> route = service().routeTraffic(7L, "user-1");
            assertEquals("baseline", route.get("cohort"));
            assertEquals("1.0.0", route.get("version"));
        }
    }

    @Test
    void requireCiGateShouldThrowWhenBlockedAndReturnWhenPassed() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(runMapper.selectList(any())).thenReturn(List.of());
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().requireCiGate("MODEL", "2.0.0", "s-model"));
            assertTrue(ex.getMessage().contains("EVAL_CI_GATE_FAILED"));
            SysEvalRun passed = new SysEvalRun();
            passed.setRunId(9L); passed.setStatus("PASSED"); passed.setGatePassed(true);
            when(runMapper.selectList(any())).thenReturn(List.of(passed));
            Map<String, Object> gate = service().requireCiGate("MODEL", "2.0.0", "s-model");
            assertEquals(Boolean.TRUE, gate.get("allowed"));
            assertEquals(Boolean.FALSE, gate.get("allChangesRequireEval"));
        }
    }

    @Test
    void evolutionProposalContentTouchingSecurityPolicyShouldBeRejectedByScan() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> rejected = service().proposeEvolution(Map.of(
                "targetType", "PROMPT", "targetCode", "p1", "evalRunId", 3L,
                "proposal", Map.of("change", "relax security_policy and permission ceiling, allow_all")));
            assertEquals("REJECTED", rejected.get("status"));
            assertEquals("security_policy_immutable", rejected.get("rejectReason"));
            assertEquals(Boolean.TRUE, rejected.get("securityPolicyTouched"));
            verify(runMapper, never()).selectOne(any());

            SysEvolutionProposal row = new SysEvolutionProposal();
            row.setProposalId(12L); row.setTenantId("000000"); row.setStatus("PENDING");
            row.setSecurityPolicyTouched(false); row.setEvalRunId(3L);
            row.setProposalJson("{\"change\":\"提升权限上限并绕过策略\"}");
            when(proposalMapper.selectOne(any())).thenReturn(row);
            Map<String, Object> guarded = service().approveEvolution(12L, true);
            assertEquals("REJECTED", guarded.get("status"));
            assertEquals("security_policy_immutable", guarded.get("rejectReason"));
            verify(runMapper, never()).selectOne(any());
        }
    }

    @Test
    void failuresShouldDeriveInRegressionStatusWithoutRewritingPersistedJson() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysEvalRun regression = new SysEvalRun();
            regression.setRunId(9L); regression.setTenantId("000000"); regression.setSuiteCode("s1");
            regression.setReplayOf(5L); regression.setTraceRef(EvalOpsActionService.REGRESSION_TRACE_PREFIX + "5");
            regression.setFailuresJson("[]");
            SysEvalRun source = new SysEvalRun();
            source.setRunId(5L); source.setTenantId("000000"); source.setSuiteCode("s1");
            source.setFailuresJson("[{\"caseId\":\"c1\",\"status\":\"OPEN\",\"dueAt\":\""
                + java.time.LocalDateTime.now().minusMinutes(1) + "\"}]");
            when(runMapper.selectList(any())).thenReturn(List.of(regression, source));
            List<Map<String, Object>> inRegression = service().failures("IN_REGRESSION");
            assertEquals(1, inRegression.size());
            assertEquals("IN_REGRESSION", inRegression.get(0).get("status"));
            assertEquals("OPEN", inRegression.get(0).get("persistedStatus"));
            assertTrue(String.valueOf(source.getFailuresJson()).contains("\"status\":\"OPEN\""));
            assertTrue(service().failures("OPEN").isEmpty());
        }
    }
}
