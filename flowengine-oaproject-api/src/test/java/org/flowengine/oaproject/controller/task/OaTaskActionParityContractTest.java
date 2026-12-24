package org.flowengine.oaproject.controller.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.service.CollabTaskActionService;
import org.flowengine.oaproject.task.application.service.OaTaskCalendarService;
import org.flowengine.oaproject.task.application.service.OaTaskLoadService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.ObjectProvider;

/** 传统页面 HTTP 入口与 AI/Agent 路径的 E-PARITY 契约测试。 */
@Tag("dev")
class OaTaskActionParityContractTest {

    @Test
    void traditionalControllerAndAiPath_shouldProduceSameCreateAssignCompleteResults() {
        OaTaskService taskService = mock(OaTaskService.class);
        OaTaskCalendarService calendarService = mock(OaTaskCalendarService.class);
        OaTaskLoadService loadService = mock(OaTaskLoadService.class);
        AiEventOutbox outbox = mock(AiEventOutbox.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<AiEventOutbox> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(outbox);
        when(taskService.createTask(any(OaTaskCreateDTO.class), eq(77L), eq("tester")))
                .thenReturn(501L, 502L);
        CollabTaskActionService actionService = new CollabTaskActionService(taskService, provider);
        OaTaskController controller = new OaTaskController(taskService, calendarService, loadService, actionService);

        OaTaskCreateDTO dto = new OaTaskCreateDTO(
                "联调任务", "desc", "normal", null, 2, null, 9L, null, null,
                null, null, null, null, null, null, null, null, null, null,
                null, 2L, null, null, null, null, null, null, null);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("77");
            login.when(LoginHelper::getUsername).thenReturn("tester");
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            R<?> created = controller.createTask(dto);
            assertEquals(501L, created.getData());
            Map<String, Object> aiCreated = actionService.create("000000", 77L, "tester",
                    "联调任务", "desc", 2, 2L, null, 9L);
            assertEquals(502L, aiCreated.get("taskId"));

            controller.assignExecutor(501L, 2L, "李四");
            actionService.assign("000000", 77L, "tester", 501L, 2L, "李四");

            controller.finishTask(501L);
            actionService.complete("000000", 77L, "tester", 501L);
        }

        ArgumentCaptor<OaTaskCreateDTO> dtoCaptor = ArgumentCaptor.forClass(OaTaskCreateDTO.class);
        verify(taskService, times(2)).createTask(dtoCaptor.capture(), eq(77L), eq("tester"));
        List<OaTaskCreateDTO> dtos = dtoCaptor.getAllValues();
        assertEquals(dtos.get(0).title(), dtos.get(1).title());
        assertEquals(dtos.get(0).description(), dtos.get(1).description());
        assertEquals(dtos.get(0).priority(), dtos.get(1).priority());
        assertEquals(dtos.get(0).ownerId(), dtos.get(1).ownerId());
        assertEquals(dtos.get(0).projectId(), dtos.get(1).projectId());

        verify(taskService, times(2)).assignExecutor(501L, 2L, "李四", 77L, "tester");
        verify(taskService, times(2)).finishTask(501L, 77L, "tester");
        verify(outbox, times(6)).append(any());
    }
}
