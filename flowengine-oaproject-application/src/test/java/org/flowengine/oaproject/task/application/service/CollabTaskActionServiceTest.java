package org.flowengine.oaproject.task.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;

@Tag("local")
class CollabTaskActionServiceTest {

    private MockedStatic<TenantHelper> tenant;

    @BeforeEach
    void bindTenant() {
        tenant = Mockito.mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    @AfterEach
    void releaseTenant() {
        tenant.close();
    }

    @Test
    void traditionalAndAiCreate_shouldUseSameActionAndEmitCreatedEvent() {
        OaTaskService taskService = mock(OaTaskService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        when(taskService.createTask(any(OaTaskCreateDTO.class), eq(1L), eq("张三")))
                .thenReturn(101L, 102L);
        CollabTaskActionService service = new CollabTaskActionService(taskService, provider);

        OaTaskCreateDTO dto = new OaTaskCreateDTO(
                "跟进客户", "desc", "normal", null, 1, null, 9L, null, null,
                null, null, null, null, null, null, null, null, null, null,
                null, 2L, null, null, null, null, null, null, null);
        Map<String, Object> traditional = service.create(1L, "张三", dto);
        Map<String, Object> ai = service.create("000000", 1L, "张三",
                "跟进客户", "desc", 1, 2L, null, 9L);

        assertEquals(101L, traditional.get("taskId"));
        assertEquals(102L, ai.get("taskId"));
        assertTrue((Boolean) traditional.get("success"));
        assertTrue((Boolean) ai.get("success"));

        ArgumentCaptor<OaTaskCreateDTO> dtoCaptor = ArgumentCaptor.forClass(OaTaskCreateDTO.class);
        verify(taskService, times(2)).createTask(dtoCaptor.capture(), eq(1L), eq("张三"));
        List<OaTaskCreateDTO> captured = dtoCaptor.getAllValues();
        assertEquals(captured.get(0).title(), captured.get(1).title());
        assertEquals(captured.get(0).description(), captured.get(1).description());
        assertEquals(captured.get(0).priority(), captured.get(1).priority());
        assertEquals(captured.get(0).ownerId(), captured.get(1).ownerId());
        assertEquals(captured.get(0).projectId(), captured.get(1).projectId());

        ArgumentCaptor<OutboxMessage> outboxCaptor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox, times(2)).append(outboxCaptor.capture());
        for (OutboxMessage message : outboxCaptor.getAllValues()) {
            assertEquals("CollabTaskCreated", message.eventType());
            assertEquals("CollabTask", message.aggregateType());
            assertTrue(message.payloadJson().contains("\"taskId\":101")
                    || message.payloadJson().contains("\"taskId\":102"));
        }
    }

    @Test
    void assignAndComplete_shouldShareActionAndEmitStandardEvents() {
        OaTaskService taskService = mock(OaTaskService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        CollabTaskActionService service = new CollabTaskActionService(taskService, provider);

        service.assign(1L, "张三", 300L, 2L, "李四");
        service.complete(1L, "张三", 300L);

        verify(taskService).assignExecutor(300L, 2L, "李四", 1L, "张三");
        verify(taskService).finishTask(300L, 1L, "张三");
        ArgumentCaptor<OutboxMessage> captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox, times(2)).append(captor.capture());
        assertEquals("CollabTaskAssigned", captor.getAllValues().get(0).eventType());
        assertEquals("CollabTaskCompleted", captor.getAllValues().get(1).eventType());
        assertTrue(captor.getAllValues().get(0).payloadJson().contains("\"executorId\":2"));
        assertTrue(captor.getAllValues().get(1).payloadJson().contains("\"taskId\":300"));
    }

    @Test
    void unauthorizedAssign_shouldFailClosedWithoutEmittingOutboxEvent() {
        OaTaskService taskService = mock(OaTaskService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        doThrow(new ServiceException("任务不存在或仅协作者可分派")).when(taskService)
                .assignExecutor(300L, 2L, "李四", 9L, "越权用户");
        CollabTaskActionService service = new CollabTaskActionService(taskService, provider);

        assertThrows(ServiceException.class, () -> service.assign(9L, "越权用户", 300L, 2L, "李四"));
        verify(outbox, never()).append(any());
    }

    @Test
    void unauthorizedComplete_shouldFailClosedWithoutEmittingOutboxEvent() {
        OaTaskService taskService = mock(OaTaskService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        doThrow(new ServiceException("任务不存在或仅协作者可完成")).when(taskService)
                .finishTask(300L, 9L, "越权用户");
        CollabTaskActionService service = new CollabTaskActionService(taskService, provider);

        assertThrows(ServiceException.class, () -> service.complete(9L, "越权用户", 300L));
        verify(outbox, never()).append(any());
    }

    @Test
    void create_shouldWriteOutboxWithTenantFromActionContext() {
        OaTaskService taskService = mock(OaTaskService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        when(taskService.createTask(any(OaTaskCreateDTO.class), eq(1L), eq("张三"))).thenReturn(777L);
        CollabTaskActionService service = new CollabTaskActionService(taskService, provider);

        tenant.when(TenantHelper::getTenantId).thenReturn("tenant-A");
        service.create("tenant-A", 1L, "张三", "租户任务", null, null, null, null, null);

        ArgumentCaptor<OutboxMessage> captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox).append(captor.capture());
        assertEquals("tenant-A", captor.getValue().tenantId());
        assertTrue(captor.getValue().payloadJson().contains("\"tenantId\":\"tenant-A\""));
        assertTrue(captor.getValue().payloadJson().contains("\"taskId\":777"));
    }
}


