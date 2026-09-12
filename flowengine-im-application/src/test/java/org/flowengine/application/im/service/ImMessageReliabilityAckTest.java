package org.flowengine.application.im.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Reliability ACK 归属：非收件人不可确认。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImMessageReliabilityAckTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, Object> valueOperations;
    @Mock
    private ImSmartChannelSelector channelSelector;
    @Mock
    private org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry wsRegistry;
    @Mock
    private org.flowengine.infrastructure.im.config.ImSseService sseService;
    @Mock
    private org.flowengine.infrastructure.im.config.ImTransportService transportService;
    @Mock
    private ImBrowserSupportDetector browserDetector;
    @Mock
    private ImOfflineQueueService offlineQueueService;

    private ImMessageReliabilityService service;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new ImMessageReliabilityService(
                redisTemplate,
                channelSelector,
                wsRegistry,
                sseService,
                transportService,
                browserDetector,
                offlineQueueService
        );
    }

    @Test
    void handleAckRejectsNonRecipient() {
        ImMessageReliabilityService.ReliableMessage msg = new ImMessageReliabilityService.ReliableMessage();
        msg.setMessageId("m1");
        msg.setFromUserId("1");
        msg.setToUserId("2");
        msg.setStatus(ImMessageReliabilityService.MessageStatus.DELIVERED);
        when(valueOperations.get("im:message:m1")).thenReturn(msg);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.handleAck("m1", "9"));
        assertTrue(ex.getMessage().contains("无权"));
        verify(valueOperations, never()).set(eq("im:ack:m1"), any(), any(Duration.class));
    }

    @Test
    void handleAckAcceptsRecipient() {
        ImMessageReliabilityService.ReliableMessage msg = new ImMessageReliabilityService.ReliableMessage();
        msg.setMessageId("m1");
        msg.setFromUserId("1");
        msg.setToUserId("2");
        msg.setStatus(ImMessageReliabilityService.MessageStatus.DELIVERED);
        msg.setPriority(ImMessageReliabilityService.MessagePriority.NORMAL);
        msg.setAttemptedChannels(java.util.Set.of());
        when(valueOperations.get("im:message:m1")).thenReturn(msg);

        assertDoesNotThrow(() -> service.handleAck("m1", "2"));
        assertEquals(ImMessageReliabilityService.MessageStatus.ACKED, msg.getStatus());
        verify(valueOperations).set(eq("im:ack:m1"), eq(true), any(Duration.class));
    }

    @Test
    void getMessageStatusDeniesStranger() {
        ImMessageReliabilityService.ReliableMessage msg = new ImMessageReliabilityService.ReliableMessage();
        msg.setMessageId("m1");
        msg.setFromUserId("1");
        msg.setToUserId("2");
        msg.setStatus(ImMessageReliabilityService.MessageStatus.PENDING);
        msg.setPriority(ImMessageReliabilityService.MessagePriority.NORMAL);
        msg.setAttemptedChannels(java.util.Set.of());
        when(valueOperations.get("im:message:m1")).thenReturn(msg);

        var result = service.getMessageStatus("m1", "9");
        assertEquals("无权查看该消息状态", result.get("error"));
    }
}
