package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEventConsumeLog;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventConsumeLogMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysEventSchemaMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-04 事件骨架：Outbox 写入、幂等消费、死信重放与租户隔离。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class EventBackboneActionServiceTest {
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock SysEventSchemaMapper schemaMapper;
    @Mock SysEventConsumeLogMapper consumeMapper;

    private EventBackboneActionService service() { return new EventBackboneActionService(outboxMapper, schemaMapper, consumeMapper, new ObjectMapper()); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void publishShouldRejectMissingPayloadAndPersistNewOutbox() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            assertTrue(assertThrows(ServiceException.class, () -> service().publish("Evt", "1.0.0", "Agg", "1", null, "c"))
                .getMessage().contains("EVENT_PAYLOAD_REQUIRED"));
            when(schemaMapper.selectOne(any())).thenReturn(null);
            Map<String, Object> out = service().publish("Evt", null, "Agg", "1", Map.of("id", "1"), "corr-1");
            assertEquals("NEW", out.get("status"));
            ArgumentCaptor<SysEventOutbox> cap = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(cap.capture());
            assertEquals("1.0.0", cap.getValue().getEventVersion());
            assertEquals(0, cap.getValue().getRetryCount());
            assertEquals("corr-1", cap.getValue().getCorrelationId());
        }
    }

    @Test
    void consumeOnceShouldBeIdempotentAndReplayShouldResetOutbox() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(consumeMapper.selectCount(any())).thenReturn(1L);
            Map<String, Object> dup = service().consumeOnce("c1", "e1");
            assertEquals(Boolean.TRUE, dup.get("duplicate"));
            assertEquals(Boolean.FALSE, dup.get("executed"));
            verify(consumeMapper, never()).insert(any(SysEventConsumeLog.class));
            when(consumeMapper.selectCount(any())).thenReturn(0L);
            Map<String, Object> first = service().consumeOnce("c1", "e1");
            assertEquals(Boolean.FALSE, first.get("duplicate"));
            assertEquals(Boolean.TRUE, first.get("executed"));
            verify(consumeMapper).insert(any(SysEventConsumeLog.class));

            SysEventOutbox row = new SysEventOutbox();
            row.setEventId("e1"); row.setStatus("DEAD"); row.setRetryCount(3); row.setLastError("boom");
            when(outboxMapper.selectOne(any())).thenReturn(row);
            Map<String, Object> replayed = service().replay("e1");
            assertEquals("NEW", replayed.get("status"));
            assertEquals(0, row.getRetryCount());
            assertEquals(null, row.getLastError());
        }
    }
}
