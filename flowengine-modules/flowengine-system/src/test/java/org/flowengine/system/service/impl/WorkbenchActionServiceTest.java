package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.service.D2BusinessDelegate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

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

/** D2-01-01 工作台双轨：真双轨委派、幂等投影与 Outbox 信封一致性。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class WorkbenchActionServiceTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Mock SysD2AiProjectionMapper projectionMapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock ObjectProvider<D2BusinessDelegate> delegateProvider;
    @Mock D2BusinessDelegate delegate;

    private D2WorkbenchActionService service() {
        D2ActionSupport support = new D2ActionSupport(outboxMapper, projectionMapper, JSON, delegateProvider);
        return new D2WorkbenchActionService(projectionMapper, support);
    }

    private LoginUser user() {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of("portal:layout:edit"));
        return u;
    }

    @Test
    void applyAiViewShouldRejectInvalidJsonBeforeDelegate() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().applyAiView("AI", "{not-json", "k1"));
            assertTrue(ex.getMessage().contains("D2_WORKBENCH_CARDS_INVALID"));
            verify(delegateProvider, never()).getIfAvailable();
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void saveShouldBeIdempotentByRequestKey() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection existing = new SysD2AiProjection();
            existing.setId(9L);
            existing.setTenantId("000000");
            existing.setAction("workbench.layout.save");
            existing.setBizRef("CLASSIC");
            existing.setPayloadJson("{\"panel\":{\"panelCode\":\"CLASSIC\"}}");
            existing.setRequestKey("k2");
            when(projectionMapper.selectOne(any())).thenReturn(existing);

            Map<String, Object> out = service().save("CLASSIC", "{\"cards\":[]}", "k2");
            assertEquals(true, out.get("idempotent"));
            assertEquals(9L, out.get("projectionId"));
            verify(delegateProvider, never()).getIfAvailable();
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void applyAiViewShouldDelegateRecordProjectionAndEmitConsistentEvent() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(delegateProvider.getIfAvailable()).thenReturn(delegate);
            when(delegate.execute(any(), any(), any(), any()))
                    .thenReturn(Map.of("panel", Map.of("panelCode", "AI", "panelName", "AI 视图")));
            when(projectionMapper.insert(any(SysD2AiProjection.class))).thenAnswer(inv -> {
                SysD2AiProjection row = inv.getArgument(0);
                row.setId(11L);
                return 1;
            });

            Map<String, Object> out = service().applyAiView("AI", "[{\"component\":\"backlog\"}]", "k3");
            assertEquals(true, out.get("success"));
            assertEquals(false, out.get("idempotent"));
            assertEquals(11L, out.get("projectionId"));

            ArgumentCaptor<SysEventOutbox> boxCaptor = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(boxCaptor.capture());
            SysEventOutbox box = boxCaptor.getValue();
            assertEquals("WorkbenchLayoutSaved", box.getEventType());
            assertEquals("000000", box.getTenantId());
            JsonNode payload = JSON.readTree(box.getPayload());
            assertEquals(box.getEventId(), payload.get("eventId").asText());
            assertEquals(box.getCorrelationId(), payload.get("correlationId").asText());
            assertEquals("workbench.layout.save", payload.get("body").get("action").asText());
            assertTrue(payload.get("body").get("dualTrack").asBoolean());
            assertFalse(box.getEventId().isBlank());
        }
    }
}