package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImUserStatusServiceBoundaryTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private ImRealtimePushService realtimePushService;
    @Mock
    private ImSseService sseService;

    private ImUserStatusService statusService;

    @BeforeEach
    void setUp() {
        statusService = new ImUserStatusService(
                stringRedisTemplate, realtimePushService, sseService);
    }

    @Test
    void normalizeUnknownFallsBackToOnline() {
        assertEquals("online", ImUserStatusService.normalize("xyz"));
        assertEquals("busy", ImUserStatusService.normalize("BUSY"));
        assertEquals("away", ImUserStatusService.normalize("away"));
        assertEquals("offline", ImUserStatusService.normalize("offline"));
    }

    @Test
    void updateBusyBroadcastsWithoutTouchingPresence() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);

        statusService.updateStatus("100", "busy");

        verify(valueOperations).set(eq("im:user_status:100"), eq("busy"), eq(7L * 24 * 3600), eq(TimeUnit.SECONDS));
        verify(realtimePushService).broadcastToWebSocket(anyString(), anySet());
        verify(sseService).broadcast(eq("user_status"), argThat(m ->
                "busy".equals(m.get("status")) && "100".equals(m.get("userId"))));
        verifyNoMoreInteractions(realtimePushService);
    }

    @Test
    void updateOfflineDoesNotMarkClusterOffline() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        statusService.updateStatus("100", "offline");
        verify(valueOperations).set(eq("im:user_status:100"), eq("offline"), anyLong(), eq(TimeUnit.SECONDS));
        // 隐身只广播状态，不碰 presence
        verify(realtimePushService).broadcastToWebSocket(anyString(), anySet());
        verify(sseService).broadcast(eq("user_status"), anyMap());
    }

    @Test
    void getUserStatusFallsBackWhenTransportOffline() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("im:user_status:200")).thenReturn("busy");
        when(realtimePushService.isOnline("200")).thenReturn(false);

        Map<String, Object> r = statusService.getUserStatus("200");
        assertEquals("offline", r.get("status"));
        assertEquals(false, r.get("online"));
    }

    @Test
    void getUserStatusKeepsBusyWhenTransportOnline() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("im:user_status:200")).thenReturn("busy");
        when(realtimePushService.isOnline("200")).thenReturn(true);

        Map<String, Object> r = statusService.getUserStatus("200");
        assertEquals("busy", r.get("status"));
        assertEquals(true, r.get("online"));
    }

    @Test
    void stealthOfflineWhileConnectedStillReportsOffline() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("im:user_status:200")).thenReturn("offline");
        when(realtimePushService.isOnline("200")).thenReturn(true);

        Map<String, Object> r = statusService.getUserStatus("200");
        assertEquals("offline", r.get("status"));
        assertEquals(false, r.get("online"));
        assertEquals(true, r.get("connected"));
    }
}
