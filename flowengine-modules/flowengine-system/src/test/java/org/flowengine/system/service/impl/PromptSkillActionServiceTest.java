package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.domain.SysPromptSkill;
import org.flowengine.system.mapper.SysEvalRunMapper;
import org.flowengine.system.mapper.SysEvalSuiteMapper;
import org.flowengine.system.mapper.SysEvolutionProposalMapper;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.flowengine.system.mapper.SysPromptSkillMapper;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-12-02 Prompt/Skill 注册、评测门禁、灰度、回滚与运行时解析。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class PromptSkillActionServiceTest {
    @Mock SysPromptSkillMapper mapper;
    @Mock SysOpsActionEventMapper traceMapper;
    @Mock SysEvalSuiteMapper suiteMapper;
    @Mock SysEvalRunMapper runMapper;
    @Mock SysReleasePlanMapper releaseMapper;
    @Mock SysEvolutionProposalMapper proposalMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private EvalOpsActionService evalOps() {
        return new EvalOpsActionService(suiteMapper, runMapper, releaseMapper, proposalMapper, objectMapper);
    }

    private PromptSkillActionService service() { return new PromptSkillActionService(mapper, evalOps(), traceMapper); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    private SysEvalRun run(long id, String suite, String type, String version, String status, double score, boolean gatewayPassed) {
        SysEvalRun r = new SysEvalRun();
        r.setRunId(id); r.setTenantId("000000"); r.setSuiteCode(suite); r.setTargetType(type);
        r.setTargetVersion(version); r.setStatus(status); r.setScore(new BigDecimal(String.valueOf(score)));
        r.setGatePassed(gatewayPassed);
        return r;
    }

    @Test
    void registerShouldRejectNonSemverAndPersistChecksum() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().register(Map.of(
                "code", "p1", "version", "v1", "kind", "PROMPT", "content", "hi", "evalSuite", "s1")));
            assertTrue(ex.getMessage().contains("PS_VERSION_SEMVER"));
            when(mapper.selectOne(any())).thenReturn(null);
            Map<String, Object> out = service().register(Map.of(
                "code", "p1", "version", "1.0.0", "kind", "PROMPT", "content", "hello", "evalSuite", "s1"));
            assertEquals("DRAFT", out.get("status"));
            assertEquals("PENDING", out.get("evalStatus"));
            assertEquals(64, String.valueOf(out.get("checksum")).length());
            ArgumentCaptor<SysPromptSkill> cap = ArgumentCaptor.forClass(SysPromptSkill.class);
            verify(mapper).insert(cap.capture());
            assertEquals(0, cap.getValue().getTrafficPercent());
        }
    }

    @Test
    void submitEvalShouldRejectMissingOrFailedRunAndOnlyPassWithRealPassingRun() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill row = new SysPromptSkill();
            row.setPsId(2L); row.setTenantId("000000"); row.setCode("p1"); row.setVersion("1.0.0");
            row.setStatus("DRAFT"); row.setEvalStatus("PENDING"); row.setKind("PROMPT"); row.setEvalSuite("s1");
            when(mapper.selectOne(any())).thenReturn(row);

            SysEvalRun failedRun = run(7L, "s1", "PROMPT", "1.0.0", "FAILED", 0.4, false);
            SysEvalRun passedRun = run(8L, "s1", "PROMPT", "1.0.0", "PASSED", 0.93, true);
            when(runMapper.selectOne(any())).thenReturn(null).thenReturn(failedRun).thenReturn(passedRun);

            ServiceException missing = assertThrows(ServiceException.class, () -> service().submitEval("p1", "1.0.0", 999L));
            assertTrue(missing.getMessage().contains("PS_EVAL_RUN_NOT_FOUND"));
            assertEquals("PENDING", row.getEvalStatus());

            Map<String, Object> failed = service().submitEval("p1", "1.0.0", 7L);
            assertEquals("FAILED", failed.get("evalStatus"));
            assertEquals(Boolean.FALSE, failed.get("passed"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service().approve("p1", "1.0.0"));
            assertTrue(ex.getMessage().contains("PS_EVAL_NOT_PASSED"));

            Map<String, Object> passed = service().submitEval("p1", "1.0.0", 8L);
            assertEquals("PASSED", passed.get("evalStatus"));
            assertEquals(Boolean.TRUE, passed.get("passed"));
            assertEquals(0, new BigDecimal("0.9300").compareTo((BigDecimal) passed.get("evalScore")));

            when(runMapper.selectList(any())).thenReturn(List.of(passedRun));
            Map<String, Object> approved = service().approve("p1", "1.0.0");
            assertEquals("GRAY", approved.get("status"));
            assertEquals(10, approved.get("trafficPercent"));
            assertEquals(1L, approved.get("approvedBy"));
        }
    }

    @Test
    void submitEvalShouldRejectCallerSuppliedScoreAndMismatchedRun() {
        ServiceException scoreRejected = assertThrows(ServiceException.class, () -> service().submitEval("p1", "1.0.0", 0.99));
        assertTrue(scoreRejected.getMessage().contains("PS_EVAL_REQUIRED"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill row = new SysPromptSkill();
            row.setPsId(2L); row.setTenantId("000000"); row.setCode("p1"); row.setVersion("1.0.0");
            row.setStatus("DRAFT"); row.setEvalStatus("PENDING"); row.setKind("PROMPT"); row.setEvalSuite("s1");
            when(mapper.selectOne(any())).thenReturn(row);
            when(runMapper.selectOne(any())).thenReturn(run(9L, "other-suite", "PROMPT", "1.0.0", "PASSED", 1.0, true));
            ServiceException mismatch = assertThrows(ServiceException.class, () -> service().submitEval("p1", "1.0.0", 9L));
            assertTrue(mismatch.getMessage().contains("PS_EVAL_RUN_MISMATCH"));
            assertEquals("PENDING", row.getEvalStatus());
        }
    }

    @Test
    void approveShouldCallCiGateEvenWhenEvalStatusSaysPassed() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill row = new SysPromptSkill();
            row.setPsId(2L); row.setTenantId("000000"); row.setCode("p1"); row.setVersion("1.0.0");
            row.setStatus("REVIEWED"); row.setEvalStatus("PASSED"); row.setKind("PROMPT"); row.setEvalSuite("s1");
            when(mapper.selectOne(any())).thenReturn(row);
            SysEvalRun failedRun = run(11L, "s1", "PROMPT", "1.0.0", "FAILED", 0.3, false);
            SysEvalRun passedRun = run(12L, "s1", "PROMPT", "1.0.0", "PASSED", 0.95, true);
            when(runMapper.selectList(any())).thenReturn(List.of()).thenReturn(List.of(failedRun)).thenReturn(List.of(passedRun));

            ServiceException noRun = assertThrows(ServiceException.class, () -> service().approve("p1", "1.0.0"));
            assertTrue(noRun.getMessage().contains("PS_EVAL_GATE_FAILED"));
            assertEquals("REVIEWED", row.getStatus());
            ServiceException failedGate = assertThrows(ServiceException.class, () -> service().approve("p1", "1.0.0"));
            assertTrue(failedGate.getMessage().contains("PS_EVAL_GATE_FAILED"));
            Map<String, Object> approved = service().approve("p1", "1.0.0");
            assertEquals("GRAY", approved.get("status"));
            assertEquals(1L, approved.get("approvedBy"));
        }
    }

    @Test
    void grayAt100ShouldDeprecateOldActiveAndRollbackShouldRestoreTarget() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill v11 = new SysPromptSkill();
            v11.setPsId(10L); v11.setTenantId("000000"); v11.setCode("p1"); v11.setVersion("1.1.0");
            v11.setKind("PROMPT"); v11.setStatus("GRAY"); v11.setEvalStatus("PASSED"); v11.setTrafficPercent(10);
            SysPromptSkill v10 = new SysPromptSkill();
            v10.setPsId(11L); v10.setTenantId("000000"); v10.setCode("p1"); v10.setVersion("1.0.0");
            v10.setKind("PROMPT"); v10.setStatus("ACTIVE"); v10.setEvalStatus("PASSED"); v10.setTrafficPercent(100);
            when(mapper.selectOne(any())).thenReturn(v11, v10);
            when(mapper.selectList(any())).thenReturn(List.of(v11, v10));
            Map<String, Object> gray = service().gray("p1", "1.1.0", 100);
            assertEquals("ACTIVE", gray.get("status"));
            assertEquals(100, gray.get("trafficPercent"));
            assertEquals("DEPRECATED", v10.getStatus());
            assertEquals(0, v10.getTrafficPercent());
            Map<String, Object> rb = service().rollback("p1", "1.0.0");
            assertEquals("ACTIVE", rb.get("status"));
            assertEquals("ROLLED_BACK", v11.getStatus());
            assertEquals("1.1.0", rb.get("rolledBackFrom"));
            assertEquals(300, rb.get("rollbackTimeBudgetSeconds"));
        }
    }

    @Test
    void resolveShouldRouteByBucketAndFallbackToActive() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill gray = new SysPromptSkill();
            gray.setCode("p1"); gray.setKind("PROMPT"); gray.setVersion("1.1.0"); gray.setContent("new");
            gray.setStatus("GRAY"); gray.setEvalStatus("PASSED"); gray.setTrafficPercent(10);
            SysPromptSkill active = new SysPromptSkill();
            active.setCode("p1"); active.setKind("PROMPT"); active.setVersion("1.0.0"); active.setContent("old");
            active.setStatus("ACTIVE"); active.setEvalStatus("PASSED"); active.setTrafficPercent(100);
            when(mapper.selectList(any())).thenReturn(List.of(gray, active));
            String grayKey = null, activeKey = null;
            for (int i = 0; i < 500 && (grayKey == null || activeKey == null); i++) {
                String k = "subject-" + i;
                int b = Math.floorMod(k.hashCode(), 100);
                if (b < 10) grayKey = k; else activeKey = k;
            }
            assertEquals("1.1.0", service().resolve("p1", grayKey).get("version"));
            assertEquals("1.0.0", service().resolve("p1", activeKey).get("version"));
            assertEquals("1.0.0", service().resolve("p1", activeKey).get("version"));
        }
    }

    @Test
    void resolveShouldPersistTraceWithResolvedVersionAndChecksum() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill active = new SysPromptSkill();
            active.setCode("p1"); active.setKind("PROMPT"); active.setVersion("1.0.0"); active.setContent("old");
            active.setChecksum("checksum-abc123"); active.setStatus("ACTIVE"); active.setEvalStatus("PASSED");
            active.setTrafficPercent(100);
            when(mapper.selectList(any())).thenReturn(List.of(active));
            Map<String, Object> out = service().resolve("p1", "subject-1");
            assertEquals(Boolean.TRUE, out.get("traceable"));
            assertEquals("sys_ops_action_event", out.get("traceTable"));
            assertEquals("checksum-abc123", out.get("checksum"));
            ArgumentCaptor<SysOpsActionEvent> cap = ArgumentCaptor.forClass(SysOpsActionEvent.class);
            verify(traceMapper).insert(cap.capture());
            SysOpsActionEvent ev = cap.getValue();
            assertEquals("prompt.resolve", ev.getAction());
            assertEquals("p1", ev.getTarget());
            assertEquals("SUCCESS", ev.getResult());
            assertEquals("000000", ev.getTenantId());
            assertEquals(1L, ev.getActorId());
            assertNotNull(ev.getDetail());
            assertTrue(ev.getDetail().contains("\"version\":\"1.0.0\""), "追踪应记录解析到的版本");
            assertTrue(ev.getDetail().contains("checksum-abc123"), "追踪应记录解析到的校验和");
        }
    }

    @Test
    void resolveForRuntimeShouldFallbackAndPersistFallbackTraceWhenNoPublishedVersion() {
        when(mapper.selectList(any())).thenReturn(List.of());
        // 无登录/无配置管理权限的运行时场景也必须可用：未发布时不抛异常，返回 null 触发回落
        Map<String, Object> out = service().resolveForRuntime("000000", "p1", "u:1");
        assertNull(out);
        ArgumentCaptor<SysOpsActionEvent> cap = ArgumentCaptor.forClass(SysOpsActionEvent.class);
        verify(traceMapper).insert(cap.capture());
        SysOpsActionEvent ev = cap.getValue();
        assertEquals("prompt.resolve", ev.getAction());
        assertEquals("FALLBACK", ev.getResult());
        assertEquals("p1", ev.getTarget());
        assertTrue(ev.getDetail().contains("no_published_prompt"), "回落必须如实标注原因");
    }

    @Test
    void resolveForRuntimeShouldResolvePublishedVersionWithoutConfigPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(null);
            SysPromptSkill active = new SysPromptSkill();
            active.setCode("p1"); active.setKind("PROMPT"); active.setVersion("2.0.0"); active.setContent("published content");
            active.setChecksum("checksum-v2"); active.setStatus("ACTIVE"); active.setEvalStatus("PASSED");
            active.setTrafficPercent(100);
            when(mapper.selectList(any())).thenReturn(List.of(active));
            Map<String, Object> out = service().resolveForRuntime("000000", "p1", "u:1");
            assertNotNull(out);
            assertEquals("2.0.0", out.get("version"));
            assertEquals("published content", out.get("content"));
            assertEquals("checksum-v2", out.get("checksum"));
            assertEquals(Boolean.TRUE, out.get("traceable"));
            ArgumentCaptor<SysOpsActionEvent> cap = ArgumentCaptor.forClass(SysOpsActionEvent.class);
            verify(traceMapper).insert(cap.capture());
            assertEquals("SUCCESS", cap.getValue().getResult());
            assertTrue(cap.getValue().getDetail().contains("checksum-v2"));
        }
    }
}
