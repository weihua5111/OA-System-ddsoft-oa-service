package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD9MobileWorkbench;
import org.flowengine.system.domain.SysD9ReplayGuard;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD9MobileWorkbenchMapper;
import org.flowengine.system.mapper.SysD9ReplayGuardMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D9-01-01 移动端工作台：投影排序、企微验签防重放、同步确认幂等与权限边界。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D9MobileActionServiceTest {

    @Mock SysD9MobileWorkbenchMapper mapper;
    @Mock SysD9ReplayGuardMapper replayGuardMapper;

    @BeforeAll
    static void initLambdaCache() {
        // 纯 Mockito 测试无 Spring 上下文，需显式初始化实体 TableInfo 才能解析 LambdaQueryWrapper
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SysD9MobileWorkbench.class);
    }
    @Mock SysEventOutboxMapper outboxMapper;

    private D9MobileActionService service() {
        return new D9MobileActionService(mapper, replayGuardMapper,
                new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper())));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private void stubAuth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant, String... perms) {
        login.when(LoginHelper::getLoginUser).thenReturn(user(perms));
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    private SysD9MobileWorkbench row(String entryType, String aggregateId, String cursor, String title) {
        SysD9MobileWorkbench r = new SysD9MobileWorkbench();
        r.setTenantId("000000");
        r.setDeviceId("dev-1");
        r.setChannel("MOBILE");
        r.setEntryType(entryType);
        r.setAggregateId(aggregateId);
        r.setSyncCursor(cursor);
        r.setTitle(title);
        r.setStatus("ACTIVE");
        return r;
    }

    @Test
    @SuppressWarnings("unchecked")
    void workbenchShouldReturnSortedProjectionCountsAndCursor() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            when(mapper.selectList(any())).thenReturn(List.of(
                    row("TODO", "agg-2", "003", "待办二"),
                    row("MESSAGE", "agg-1", "001", "消息一"),
                    row("TODO", "agg-1", "002", "待办一")));
            Map<String, Object> out = service().workbench("MOBILE", "dev-1", null, "000");
            assertEquals("000000", out.get("tenantId"));
            assertEquals("MOBILE", out.get("channel"));
            assertEquals("dev-1", out.get("deviceId"));
            assertEquals("003", out.get("syncCursor"));
            List<Map<String, Object>> entries = (List<Map<String, Object>>) out.get("entries");
            assertEquals(3, entries.size());
            assertEquals("MESSAGE", entries.get(0).get("entryType"));
            assertEquals("agg-1", entries.get(0).get("aggregateId"));
            assertEquals("TODO", entries.get(1).get("entryType"));
            assertEquals("agg-1", entries.get(1).get("aggregateId"));
            assertEquals("agg-2", entries.get(2).get("aggregateId"));
            assertEquals(Set.of("entryType", "aggregateId", "title", "status", "syncCursor"), entries.get(0).keySet());
            Map<String, Integer> counts = (Map<String, Integer>) out.get("counts");
            assertEquals(1, counts.get("MESSAGE"));
            assertEquals(2, counts.get("TODO"));
            assertEquals(0, counts.get("APPROVAL"));
            assertEquals(0, counts.get("TASK"));
            assertEquals(0, counts.get("CALENDAR"));
            ArgumentCaptor<LambdaQueryWrapper<SysD9MobileWorkbench>> cap = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
            verify(mapper).selectList(cap.capture());
            String sql = cap.getValue().getSqlSegment();
            assertTrue(sql.contains("tenant_id"));
            assertTrue(sql.contains("channel"));
            assertTrue(sql.contains("device_id"));
            assertTrue(sql.contains("sync_cursor >"));
        }
    }

    @Test
    void workbenchShouldRejectInvalidChannel() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().workbench("WEB", "dev-1", null, null));
            assertTrue(ex.getMessage().contains("D9_MOBILE_CHANNEL_INVALID"));
            verify(mapper, never()).selectList(any());
        }
    }

    @Test
    void workbenchShouldRejectMissingQueryPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().workbench("WECOM", "dev-1", null, null));
            assertTrue(ex.getMessage().contains("D8_FORBIDDEN"));
            verify(mapper, never()).selectList(any());
        }
    }

    @Test
    void wecomVerifyShouldValidateHmacAndPersistNonce() {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String secret = "wecom-upstream-secret";
        String payload = "000000|ticket-1|" + ts + "|nonce-1";
        String signature = new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper()))
                .hmacSha256(secret, payload);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            Map<String, Object> out = service().verifyWecomTicket("ticket-1", ts, "nonce-1", signature, secret);
            assertEquals(true, out.get("verified"));
            assertEquals("WECOM", out.get("channel"));
            assertEquals("ticket-1", out.get("ticket"));
            assertEquals(ts, out.get("timestamp"));
            assertEquals("nonce-1", out.get("nonce"));
            assertFalse(out.containsKey("secret"));
            ArgumentCaptor<SysD9ReplayGuard> cap = ArgumentCaptor.forClass(SysD9ReplayGuard.class);
            verify(replayGuardMapper).insert(cap.capture());
            assertEquals("WECOM_TICKET", cap.getValue().getChannel());
            assertEquals("nonce-1", cap.getValue().getNonce());
            assertEquals("000000", cap.getValue().getTenantId());
        }
    }

    @Test
    void wecomVerifyShouldBlockReplayedNonce() {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String secret = "wecom-upstream-secret";
        String signature = new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper()))
                .hmacSha256(secret, "000000|ticket-1|" + ts + "|nonce-1");
        SysD9ReplayGuard existing = new SysD9ReplayGuard();
        existing.setTenantId("000000");
        existing.setChannel("WECOM_TICKET");
        existing.setNonce("nonce-1");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            when(replayGuardMapper.selectOne(any())).thenReturn(existing);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().verifyWecomTicket("ticket-1", ts, "nonce-1", signature, secret));
            assertTrue(ex.getMessage().contains("D9_REPLAY_DETECTED"));
            verify(replayGuardMapper, never()).insert(any(SysD9ReplayGuard.class));
        }
    }

    @Test
    void wecomVerifyShouldRejectInvalidSignature() {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().verifyWecomTicket("ticket-1", ts, "nonce-1", "bad-signature", "secret"));
            assertTrue(ex.getMessage().contains("D9_SIGNATURE_INVALID"));
            verify(replayGuardMapper, never()).insert(any(SysD9ReplayGuard.class));
        }
    }

    @Test
    void wecomVerifyShouldRejectExpiredTimestamp() {
        String expired = String.valueOf(Instant.now().getEpochSecond() - 900);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().verifyWecomTicket("ticket-1", expired, "nonce-1", "sig", "secret"));
            assertTrue(ex.getMessage().contains("D9_SIGNATURE_EXPIRED"));
            verify(replayGuardMapper, never()).insert(any(SysD9ReplayGuard.class));
        }
    }

    @Test
    void ackSyncShouldPersistAndEmitEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:edit");
            login.when(LoginHelper::getUserId).thenReturn(1L);
            Map<String, Object> out = service().ackSync("dev-1", "202702050001", "req-ack-1");
            assertEquals("dev-1", out.get("deviceId"));
            assertEquals("202702050001", out.get("syncCursor"));
            assertEquals("ACKED", out.get("status"));
            assertEquals(false, out.get("replayed"));
            ArgumentCaptor<SysD9MobileWorkbench> cap = ArgumentCaptor.forClass(SysD9MobileWorkbench.class);
            verify(mapper).insert(cap.capture());
            assertEquals("SYNC_ACK", cap.getValue().getChannel());
            assertEquals("SYNC", cap.getValue().getEntryType());
            assertEquals("ACKED", cap.getValue().getStatus());
            assertEquals("req-ack-1", cap.getValue().getRequestKey());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9MobileSynced", ev.getValue().getEventType());
            assertEquals("D9MobileWorkbench", ev.getValue().getAggregateType());
        }
    }

    @Test
    void ackSyncShouldBeIdempotentOnDuplicateRequestKey() {
        SysD9MobileWorkbench existing = row("SYNC", "dev-1", "202702050001", "");
        existing.setChannel("SYNC_ACK");
        existing.setStatus("ACKED");
        existing.setRequestKey("req-ack-1");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:edit");
            when(mapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> out = service().ackSync("dev-1", "202702050002", "req-ack-1");
            assertEquals(true, out.get("replayed"));
            assertEquals("202702050001", out.get("syncCursor"));
            verify(mapper, never()).insert(any(SysD9MobileWorkbench.class));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void ackSyncShouldRejectMissingEditPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubAuth(login, tenant, "system:mobile:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().ackSync("dev-1", "202702050001", "req-ack-1"));
            assertTrue(ex.getMessage().contains("D8_FORBIDDEN"));
            verify(mapper, never()).insert(any(SysD9MobileWorkbench.class));
        }
    }
}
