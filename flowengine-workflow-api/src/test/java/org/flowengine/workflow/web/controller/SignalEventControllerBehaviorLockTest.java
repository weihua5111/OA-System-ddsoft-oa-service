package org.flowengine.workflow.web.controller;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.SignalEventService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SignalEventController 委托与异常文案行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：管理员守卫文案、发送/广播失败前缀文案、订阅查询只捕获
 * IllegalArgumentException（RuntimeException 原样上抛）——改绑 domain 端口后断言一字不改复验。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SignalEventController 委托与异常文案")
@Tag("dev")
class SignalEventControllerBehaviorLockTest {

    @Mock
    private SignalEventService signalEventService;

    @InjectMocks
    private SignalEventController controller;

    private static SignalEventController.SignalSendDTO sendDto() {
        SignalEventController.SignalSendDTO dto = new SignalEventController.SignalSendDTO();
        dto.setSignalName("sig");
        dto.setExecutionId("exec-1");
        dto.setVariables(Map.of("k", "v"));
        return dto;
    }

    private static SignalEventController.SignalBroadcastDTO broadcastDto() {
        SignalEventController.SignalBroadcastDTO dto = new SignalEventController.SignalBroadcastDTO();
        dto.setSignalName("sig");
        dto.setVariables(Map.of("k", "v"));
        return dto;
    }

    @Test
    @DisplayName("sendSignal 三参原样委托并返回引擎结果")
    void sendSignal委托() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            Map<String, Object> result = Map.of("sent", true);
            when(signalEventService.sendSignal("sig", "exec-1", Map.of("k", "v"))).thenReturn(result);
            R<?> r = controller.sendSignal(sendDto());
            assertThat(r.getCode()).isEqualTo(200);
            assertThat(r.getData()).isSameAs(result);
        }
    }

    @Test
    @DisplayName("sendSignal 非管理员抛 403 文案且不触碰引擎")
    void sendSignal非管理员守卫() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> controller.sendSignal(sendDto()))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("无权限发送引擎信号，请联系管理员");
            verifyNoInteractions(signalEventService);
        }
    }

    @Test
    @DisplayName("sendSignal IllegalArgumentException 原文透传，RuntimeException 加前缀「信号发送失败: 」")
    void sendSignal异常文案() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            when(signalEventService.sendSignal("sig", "exec-1", Map.of("k", "v")))
                    .thenThrow(new IllegalArgumentException("信号名不能为空"));
            assertThat(controller.sendSignal(sendDto()).getMsg()).isEqualTo("信号名不能为空");

            org.mockito.Mockito.doThrow(new IllegalStateException("boom"))
                    .when(signalEventService).sendSignal("sig", "exec-1", Map.of("k", "v"));
            assertThat(controller.sendSignal(sendDto()).getMsg()).isEqualTo("信号发送失败: boom");
        }
    }

    @Test
    @DisplayName("broadcastSignal 委托 sendSignalGlobal，失败前缀「信号广播失败: 」")
    void broadcastSignal异常文案() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            Map<String, Object> result = Map.of("sent", 2);
            when(signalEventService.sendSignalGlobal("sig", Map.of("k", "v"))).thenReturn(result);
            assertThat(controller.broadcastSignal(broadcastDto()).getData()).isSameAs(result);

            when(signalEventService.sendSignalGlobal("sig", Map.of("k", "v")))
                    .thenThrow(new IllegalStateException("boom"));
            assertThat(controller.broadcastSignal(broadcastDto()).getMsg()).isEqualTo("信号广播失败: boom");
        }
    }

    @Test
    @DisplayName("broadcastSignal 非管理员抛 403 文案")
    void broadcastSignal非管理员守卫() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> controller.broadcastSignal(broadcastDto()))
                    .hasMessage("无权限发送引擎信号，请联系管理员");
            verifyNoInteractions(signalEventService);
        }
    }

    @Test
    @DisplayName("listSubscriptions 透传 nameLike（含 null）")
    void listSubscriptions透传() {
        List<Map<String, Object>> list = List.of(Map.of("name", "sig"));
        when(signalEventService.listSignalSubscriptions(null)).thenReturn(list);
        assertThat(controller.listSubscriptions(null).getData()).isSameAs(list);
        verify(signalEventService).listSignalSubscriptions(null);
    }

    @Test
    @DisplayName("listByInstance 只捕获 IllegalArgumentException，RuntimeException 原样上抛")
    void listByInstance异常边界() {
        when(signalEventService.listSignalSubscriptionsByProcessInstance("p1"))
                .thenThrow(new IllegalArgumentException("流程实例ID不能为空"));
        assertThat(controller.listByInstance("p1").getMsg()).isEqualTo("流程实例ID不能为空");

        org.mockito.Mockito.doThrow(new IllegalStateException("boom"))
                .when(signalEventService).listSignalSubscriptionsByProcessInstance("p1");
        assertThatThrownBy(() -> controller.listByInstance("p1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");
    }

    @Test
    @DisplayName("countSubscriptions 委托并返回计数，IllegalArgumentException 原文透传")
    void countSubscriptions委托() {
        when(signalEventService.countSignalSubscriptions("sig")).thenReturn(3L);
        assertThat(controller.countSubscriptions("sig").getData()).isEqualTo(3L);

        when(signalEventService.countSignalSubscriptions("sig"))
                .thenThrow(new IllegalArgumentException("信号名不能为空"));
        assertThat(controller.countSubscriptions("sig").getMsg()).isEqualTo("信号名不能为空");
    }
}