package org.flowengine.infrastructure.im.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 第二十波 im9：ImWebSocketSessionRegistry 端口方法契约测试。
 *
 * <p>锁定 {@code sendTextViaFirstOpenSession} 与
 * {@code ImMessageReliabilityService} / {@code ImMqttService} 改造前三段式
 * （{@code get(userId) -> isOpen -> sendMessage(TextMessage)}）逐字等价：
 * 只投递第一条打开的连接、同步写、异常原样上抛（区别于 {@code send} 的全连接异步扇出）。</p>
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImWebSocketSessionRegistryPortContractTest {

    @Mock
    private ImDynamicConfigService dynamicConfigService;
    @Mock
    private ImClusterPushBridge clusterPushBridge;
    @Mock
    private ImSseService sseService;
    @Mock
    private MeterRegistry meterRegistry;
    @Mock
    private WebSocketSession session;

    private ImWebSocketSessionRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new ImWebSocketSessionRegistry(
                dynamicConfigService, clusterPushBridge, sseService, meterRegistry);
    }

    @Test
    void 打开连接存在时同步投递原文本并返回真() throws Exception {
        when(dynamicConfigService.getCurrentConfig())
                .thenReturn(new org.flowengine.im.domain.model.value.ImDynamicConfig());
        when(session.isOpen()).thenReturn(true);
        registry.register("u1", session);

        assertTrue(registry.sendTextViaFirstOpenSession("u1", "{\"a\":1}"));

        ArgumentCaptor<TextMessage> sent = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(sent.capture());
        assertEquals("{\"a\":1}", sent.getValue().getPayload());
    }

    @Test
    void 会话已关闭时返回假且不发送() throws Exception {
        when(dynamicConfigService.getCurrentConfig())
                .thenReturn(new org.flowengine.im.domain.model.value.ImDynamicConfig());
        when(session.isOpen()).thenReturn(false);
        registry.register("u1", session);

        assertFalse(registry.sendTextViaFirstOpenSession("u1", "{}"));

        verify(session, never()).sendMessage(any(TextMessage.class));
    }

    @Test
    void 无该用户连接时返回假() throws Exception {
        assertFalse(registry.sendTextViaFirstOpenSession("nobody", "{}"));
        verify(session, never()).sendMessage(any(TextMessage.class));
    }

    @Test
    void 发送异常原样上抛由调用方处置() throws Exception {
        when(dynamicConfigService.getCurrentConfig())
                .thenReturn(new org.flowengine.im.domain.model.value.ImDynamicConfig());
        when(session.isOpen()).thenReturn(true);
        org.mockito.Mockito.doThrow(new IOException("boom")).when(session).sendMessage(any(TextMessage.class));
        registry.register("u1", session);

        IOException ex = assertThrows(IOException.class,
                () -> registry.sendTextViaFirstOpenSession("u1", "{}"));
        assertEquals("boom", ex.getMessage());
    }
}
