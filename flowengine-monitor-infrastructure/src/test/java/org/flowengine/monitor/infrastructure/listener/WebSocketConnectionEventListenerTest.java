package org.flowengine.monitor.infrastructure.listener;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.websocket.event.WebSocketConnectionEvent;
import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * WebSocket连接事件监听器行为锁定测试。
 * 锁定：浏览器/操作系统未知值回落缺省（Chrome/Windows，unknown 忽略大小写）、
 * 部门/客户端/设备缺省、connectionType 恒 NOTIFICATION、location 恒空串、
 * 断开原因缺省 CLOSED 且 1006 强制 ABNORMAL_CLOSE、监控旁路异常不上抛。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class WebSocketConnectionEventListenerTest {

    @Mock
    private IMonitorWebSocketLogDomainService webSocketLogDomainService;

    @InjectMocks
    private WebSocketConnectionEventListener listener;

    private LoginUser loginUser() {
        LoginUser user = new LoginUser();
        user.setUserId(9L);
        user.setUsername("张三");
        user.setTenantId("t1");
        user.setDeptName("研发部");
        user.setBrowser("Firefox");
        user.setOs("Linux");
        user.setClientKey("desktop");
        user.setDeviceType("pc");
        return user;
    }

    private WebSocketConnectionEvent connectEvent(LoginUser user) {
        return WebSocketConnectionEvent.connect("s1", user, "1.2.3.4");
    }

    @Test
    void 空事件_直接忽略() {
        listener.handleWebSocketConnectionEvent(null);
        verifyNoInteractions(webSocketLogDomainService);
    }

    @Test
    void 连接事件_未登录用户不落库() {
        listener.handleWebSocketConnectionEvent(connectEvent(null));
        verifyNoInteractions(webSocketLogDomainService);
    }

    @Test
    void 连接事件_完整信息原样透传且类型恒NOTIFICATION地点恒空串() {
        listener.handleWebSocketConnectionEvent(connectEvent(loginUser()));
        verify(webSocketLogDomainService).recordConnection("s1", 9L, "张三", "研发部", "1.2.3.4",
                "", "Firefox", "Linux", "pc", "desktop", "NOTIFICATION", "t1");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"unknown", "UNKNOWN", "Unknown"})
    void 连接事件_浏览器缺失或未知回落Chrome(String browser) {
        LoginUser user = loginUser();
        user.setBrowser(browser);
        listener.handleWebSocketConnectionEvent(connectEvent(user));
        verify(webSocketLogDomainService).recordConnection(anyString(), anyLong(), anyString(), anyString(),
                anyString(), anyString(), eq("Chrome"), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"unknown", "UNKNOWN", "Unknown"})
    void 连接事件_操作系统缺失或未知回落Windows(String os) {
        LoginUser user = loginUser();
        user.setOs(os);
        listener.handleWebSocketConnectionEvent(connectEvent(user));
        verify(webSocketLogDomainService).recordConnection(anyString(), anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyString(), eq("Windows"), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 连接事件_部门客户端设备缺省口径() {
        LoginUser user = loginUser();
        user.setDeptName(null);
        user.setClientKey(null);
        user.setDeviceType(null);
        listener.handleWebSocketConnectionEvent(connectEvent(user));
        verify(webSocketLogDomainService).recordConnection("s1", 9L, "张三", "", "1.2.3.4",
                "", "Firefox", "Linux", "web", "web", "NOTIFICATION", "t1");
    }

    @Test
    void 连接事件_落库异常静默吞掉() {
        doThrow(new RuntimeException("db down")).when(webSocketLogDomainService)
                .recordConnection(anyString(), anyLong(), anyString(), anyString(), anyString(), anyString(),
                        anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
        assertDoesNotThrow(() -> listener.handleWebSocketConnectionEvent(connectEvent(loginUser())));
    }

    @Test
    void 断开事件_无原因无状态码缺省CLOSED() {
        WebSocketConnectionEvent event = new WebSocketConnectionEvent();
        event.setEventType("DISCONNECT");
        event.setSessionId("s1");
        listener.handleWebSocketConnectionEvent(event);
        verify(webSocketLogDomainService).recordDisconnect("s1", "CLOSED");
    }

    @Test
    void 断开事件_状态码1006强制ABNORMAL_CLOSE覆盖已有原因() {
        WebSocketConnectionEvent event = WebSocketConnectionEvent.disconnect("s1", null, null, 1006, "user quit");
        listener.handleWebSocketConnectionEvent(event);
        verify(webSocketLogDomainService).recordDisconnect("s1", "ABNORMAL_CLOSE");
    }

    @Test
    void 断开事件_非1006保留原因() {
        WebSocketConnectionEvent event = WebSocketConnectionEvent.disconnect("s1", null, null, 1000, "user quit");
        listener.handleWebSocketConnectionEvent(event);
        verify(webSocketLogDomainService).recordDisconnect("s1", "user quit");
    }

    @Test
    void 未知事件类型_不落库() {
        WebSocketConnectionEvent event = new WebSocketConnectionEvent();
        event.setEventType("HEARTBEAT");
        event.setSessionId("s1");
        listener.handleWebSocketConnectionEvent(event);
        verifyNoInteractions(webSocketLogDomainService);
    }

    @Test
    void 断开事件_落库异常静默吞掉() {
        doThrow(new RuntimeException("db down")).when(webSocketLogDomainService).recordDisconnect(anyString(), any());
        WebSocketConnectionEvent event = WebSocketConnectionEvent.disconnect("s1", null, null, 1000, null);
        assertDoesNotThrow(() -> listener.handleWebSocketConnectionEvent(event));
    }
}