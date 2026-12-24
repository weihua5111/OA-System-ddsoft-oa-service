package org.flowengine.web.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.config.TenantWriteGuardFilter;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.infrastructure.persistence.outbox.JdbcAiEventOutbox;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.service.CollabTaskActionService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.workai.application.support.AiContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/** D0-01-02 E-SEC 跨租户拒绝矩阵单元验收。 */
@Tag("dev")
class TenantIsolationMatrixTest {

    @Test
    void missingTenantContext_shouldBeRejectedAndAudited() {
        ListAppender<ILoggingEvent> audit = attachAudit();
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn(null);
            ServiceException e = assertThrows(ServiceException.class, TenantIsolationGuard::requireTenantId);
            assertTrue(e.getMessage().contains(TenantIsolationGuard.CODE_MISSING_TENANT));
            assertTrue(audit.list.stream().anyMatch(ev -> ev.getFormattedMessage()
                    .contains("[TENANT_ACCESS_DENIED] code=" + TenantIsolationGuard.CODE_MISSING_TENANT)));
        } finally {
            detachAudit(audit);
        }
    }

    @Test
    void crossTenantRequest_shouldBeRejectedAndAudited() {
        ListAppender<ILoggingEvent> audit = attachAudit();
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            ServiceException e = assertThrows(ServiceException.class,
                    () -> TenantIsolationGuard.requireTenantForRequest("tenant-B", "matrix.read"));
            assertTrue(e.getMessage().contains(TenantIsolationGuard.CODE_CROSS_TENANT));
            ILoggingEvent event = audit.list.stream().filter(ev -> ev.getFormattedMessage()
                    .contains("[TENANT_ACCESS_DENIED]")).findFirst().orElseThrow();
            assertEquals(Level.WARN, event.getLevel());
            String message = event.getFormattedMessage();
            assertTrue(message.contains("currentTenant=tenant-A"));
            assertTrue(message.contains("requestedTenant=tenant-B"));
            assertTrue(message.contains("resource=matrix.read"));
        } finally {
            detachAudit(audit);
        }
    }

    @Test
    void sameTenantAndExplicitBind_shouldPass() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            assertEquals("tenant-A", TenantIsolationGuard.requireTenantForRequest("tenant-A", "matrix.write"));
            TenantIsolationGuard.requireSameTenant("tenant-A", "matrix.resource");
            tenant.when(TenantHelper::getTenantId).thenReturn(null);
            assertEquals("tenant-B", TenantIsolationGuard.requireTenantForRequest("tenant-B", "matrix.async"));
        }
    }

    @Test
    void crossTenantResource_shouldBeRejected() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            ServiceException e = assertThrows(ServiceException.class,
                    () -> TenantIsolationGuard.requireSameTenant("tenant-B", "knowledge.read"));
            assertTrue(e.getMessage().contains(TenantIsolationGuard.CODE_CROSS_TENANT));
        }
    }

    @Test
    void aiContextAndOutbox_shouldRejectBlankTenant() {
        assertThrows(IllegalArgumentException.class, () -> new AiContext(" ", 1L, 1L, false, "127.0.0.1"));
        JdbcAiEventOutbox outbox = new JdbcAiEventOutbox(null);
        assertThrows(IllegalArgumentException.class, () -> outbox.append(new OutboxMessage(
                "e-1", "CollabTaskCreated", "CollabTask", "1", " ", "1", "{}")));
    }

    @Test
    void collabTaskCrossTenantAction_shouldRejectBeforeWriteAndOutbox() {
        OaTaskService taskService = mock(OaTaskService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        org.springframework.beans.factory.ObjectProvider<AiEventOutbox> provider = mock(
                org.springframework.beans.factory.ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        CollabTaskActionService service = new CollabTaskActionService(taskService, provider);
        OaTaskCreateDTO dto = new OaTaskCreateDTO(
                "跨租户任务", "desc", "normal", null, 1, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null);

        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            assertThrows(ServiceException.class, () -> service.create("tenant-B", 1L, "张三", dto));
            assertThrows(ServiceException.class, () -> service.assign("tenant-B", 1L, "张三", 9L, 2L, "李四"));
            assertThrows(ServiceException.class, () -> service.complete("tenant-B", 1L, "张三", 9L));
        }
        verify(taskService, never()).createTask(any(), any(), any());
        verify(taskService, never()).assignExecutor(any(), any(), any(), any(), any());
        verify(taskService, never()).finishTask(any(), any(), any());
        verify(outbox, never()).append(any());
    }

    @Test
    void requestFilter_shouldExposeTenantIdInMdcAndClearAfterChain() throws Exception {
        TenantWriteGuardFilter filter = new TenantWriteGuardFilter();
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(request.getMethod()).thenReturn("GET");
        AtomicReference<String> captured = new AtomicReference<>();
        FilterChain chain = (req, res) -> captured.set(MDC.get("tenantId"));
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("tenant-A");
            tenant.when(TenantHelper::isEnable).thenReturn(true);
            filter.doFilter(request, response, chain);
        }
        assertEquals("tenant-A", captured.get());
        assertNull(MDC.get("tenantId"));
    }

    private static ListAppender<ILoggingEvent> attachAudit() {
        Logger logger = (Logger) LoggerFactory.getLogger("TENANT_ACCESS_AUDIT");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detachAudit(ListAppender<ILoggingEvent> appender) {
        ((Logger) LoggerFactory.getLogger("TENANT_ACCESS_AUDIT")).detachAppender(appender);
        appender.stop();
    }
}
