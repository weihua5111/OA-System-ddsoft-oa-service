package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImDevicePresenceAndKickBoundaryTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private HashOperations<String, Object, Object> hashOperations;
    @Mock
    private ImWebSocketSessionRegistry wsRegistry;
    @Mock
    private ImRealtimePushService realtimePushService;

    private ImDevicePresenceService presenceService;
    private ImDeviceKickService kickService;

    @BeforeEach
    void setUp() {
        presenceService = new ImDevicePresenceService(stringRedisTemplate);
        kickService = new ImDeviceKickService(presenceService, wsRegistry, realtimePushService);
    }

    @Test
    void registerNormalizesTabletType() {
        when(stringRedisTemplate.opsForHash()).thenReturn(hashOperations);

        presenceService.register("100", "dev-1", "ipad", null);

        ArgumentCaptor<String> jsonCap = ArgumentCaptor.forClass(String.class);
        verify(hashOperations).put(eq("im:devices:100"), eq("dev-1"), jsonCap.capture());
        assertTrue(jsonCap.getValue().contains("TABLET"));
        verify(stringRedisTemplate).expire(eq("im:devices:100"), eq(24L * 3600), eq(TimeUnit.SECONDS));
    }

    @Test
    void listSkipsExpiredDevices() throws Exception {
        when(stringRedisTemplate.opsForHash()).thenReturn(hashOperations);
        long expired = System.currentTimeMillis() - 200_000L;
        String json = "{\"deviceId\":\"old\",\"deviceType\":\"WEB\",\"lastActive\":" + expired + ",\"online\":true}";
        when(hashOperations.entries("im:devices:100")).thenReturn(Map.of("old", json));

        List<Map<String, Object>> list = presenceService.listDevices("100");
        assertTrue(list.isEmpty());
        verify(hashOperations).delete("im:devices:100", "old");
    }

    @Test
    void kickRejectsSelfDevice() {
        Map<String, Object> r = kickService.kick("100", "same", "same");
        assertEquals(false, r.get("success"));
        assertEquals("不能踢出当前设备", r.get("error"));
        verifyNoInteractions(wsRegistry, realtimePushService);
    }

    @Test
    void kickClosesWsAndUnregisters() {
        when(wsRegistry.closeByDeviceId("100", "other")).thenReturn(1);
        when(stringRedisTemplate.opsForHash()).thenReturn(hashOperations);

        Map<String, Object> r = kickService.kick("100", "other", "mine");
        assertEquals(true, r.get("success"));
        verify(realtimePushService).pushToUser(eq("100"), argThat(m ->
                "device_kick".equals(m.get("type")) && "other".equals(m.get("deviceId"))));
        verify(wsRegistry).closeByDeviceId("100", "other");
        verify(hashOperations).delete("im:devices:100", "other");
    }

    @Test
    void kickRejectsBlankParams() {
        Map<String, Object> r = kickService.kick("100", " ", null);
        assertEquals(false, r.get("success"));
    }
}
