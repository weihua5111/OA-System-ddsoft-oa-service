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
}
