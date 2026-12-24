package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysPromptSkill;
import org.flowengine.system.mapper.SysPromptSkillMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    private PromptSkillActionService service() { return new PromptSkillActionService(mapper); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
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
    void failedEvalShouldBlockApproveAndPassedEvalShouldEnterTenPercentGray() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysPromptSkill row = new SysPromptSkill();
            row.setPsId(2L); row.setTenantId("000000"); row.setCode("p1"); row.setVersion("1.0.0");
            row.setStatus("DRAFT"); row.setEvalStatus("PENDING"); row.setKind("PROMPT");
            when(mapper.selectOne(any())).thenReturn(row);
            Map<String, Object> failed = service().submitEval("p1", "1.0.0", 0.79);
            assertEquals("FAILED", failed.get("evalStatus"));
            assertEquals(Boolean.FALSE, failed.get("passed"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service().approve("p1", "1.0.0"));
            assertTrue(ex.getMessage().contains("PS_EVAL_NOT_PASSED"));
            Map<String, Object> passed = service().submitEval("p1", "1.0.0", 0.81);
            assertEquals("PASSED", passed.get("evalStatus"));
            Map<String, Object> approved = service().approve("p1", "1.0.0");
            assertEquals("GRAY", approved.get("status"));
            assertEquals(10, approved.get("trafficPercent"));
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
}
