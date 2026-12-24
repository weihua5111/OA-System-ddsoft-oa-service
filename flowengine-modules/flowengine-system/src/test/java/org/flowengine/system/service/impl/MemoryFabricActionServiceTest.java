package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysMemoryEntry;
import org.flowengine.system.mapper.SysMemoryAuditMapper;
import org.flowengine.system.mapper.SysMemoryEntryMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-10 记忆织体：类型校验、冲突取代、TTL、软删审计与上下文预算。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class MemoryFabricActionServiceTest {
    @Mock SysMemoryEntryMapper entryMapper;
    @Mock SysMemoryAuditMapper auditMapper;

    private MemoryFabricActionService service() { return new MemoryFabricActionService(entryMapper, auditMapper); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void writeShouldRejectUnknownTypeAndSupersedeConflictingKey() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            assertTrue(assertThrows(ServiceException.class, () -> service().write(Map.of(
                "memoryType", "UNKNOWN", "content", "x"))).getMessage().contains("MEMORY_TYPE_INVALID"));
            SysMemoryEntry prev = new SysMemoryEntry();
            prev.setMemoryId(5L); prev.setVersion(1); prev.setStatus("ACTIVE"); prev.setContent("旧值");
            when(entryMapper.selectList(any())).thenReturn(List.of(prev));
            Map<String, Object> out = service().write(Map.of("memoryType", "WORK", "subjectId", "u1",
                "memoryKey", "k1", "content", "新值", "ttlSeconds", 60));
            assertEquals("CONFLICT_SUPERSEDED", out.get("conflict"));
            assertEquals(2, out.get("version"));
            assertEquals("SUPERSEDED", prev.getStatus());
            assertTrue(out.get("expiresAt") != null);
            verify(entryMapper).updateById(prev);
            verify(auditMapper, times(2)).insert(any(org.flowengine.system.domain.SysMemoryAudit.class));
        }
    }

    @Test
    void deleteShouldSoftDeleteAndAudit() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysMemoryEntry row = new SysMemoryEntry();
            row.setMemoryId(6L); row.setStatus("ACTIVE");
            when(entryMapper.selectOne(any())).thenReturn(row);
            Map<String, Object> out = service().delete(6L);
            assertEquals("DELETED", out.get("status"));
            assertEquals("DELETED", row.getStatus());
            verify(auditMapper).insert(any(org.flowengine.system.domain.SysMemoryAudit.class));
        }
    }

    @Test
    void contextGraphShouldClampBudgetAndMarkTruncation() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysMemoryEntry a = new SysMemoryEntry(); a.setMemoryId(1L); a.setContent("a".repeat(400)); a.setStatus("ACTIVE"); a.setUpdatedAt(LocalDateTime.now());
            SysMemoryEntry b = new SysMemoryEntry(); b.setMemoryId(2L); b.setContent("b".repeat(400)); b.setStatus("ACTIVE"); b.setUpdatedAt(LocalDateTime.now());
            when(entryMapper.selectList(any())).thenReturn(List.of(a, b));
            Map<String, Object> g = service().contextGraph("u1", null, 50);
            assertEquals(200, g.get("tokenBudget"));
            assertEquals(1, ((List<?>) g.get("memories")).size());
            assertEquals(Boolean.TRUE, g.get("truncated"));
            assertTrue(((Integer) g.get("baselineTokens")) >= 400);
        }
    }
}
