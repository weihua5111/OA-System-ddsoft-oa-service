package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 集群 presence Set + 远端转发单元测试（不启动 Pub/Sub 容器）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImClusterPushBridgeTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisConnectionFactory connectionFactory;
    @Mock
    private SetOperations<String, String> setOperations;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private ImClusterPushBridge bridge;

    @BeforeEach
    void setUp() {
        // lenient：onMessage 用例不经过 opsForSet / opsForValue
        lenient().when(stringRedisTemplate.opsForSet()).thenReturn(setOperations);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        bridge = new ImClusterPushBridge(stringRedisTemplate, connectionFactory);
    }

    @Test
    void markOnlineWritesSetAndClearsLegacyString() {
        bridge.markOnline("u1");
        verify(setOperations).add("im:presence:s:u1", bridge.getInstanceId());
        verify(stringRedisTemplate).expire(eq("im:presence:s:u1"), eq(120L), eq(TimeUnit.SECONDS));
        verify(stringRedisTemplate).delete("im:presence:u1");
    }

    @Test
    void markOfflineRemovesSelfOnly() {
        when(setOperations.remove("im:presence:s:u1", bridge.getInstanceId())).thenReturn(1L);
        when(setOperations.size("im:presence:s:u1")).thenReturn(1L);
        when(valueOperations.get("im:presence:u1")).thenReturn("other-instance");

        bridge.markOffline("u1");

        verify(setOperations).remove("im:presence:s:u1", bridge.getInstanceId());
        verify(stringRedisTemplate, never()).delete("im:presence:s:u1");
        verify(stringRedisTemplate, never()).delete("im:presence:u1");
    }

    @Test
    void remoteInstancesOfFiltersSelfAndReadsLegacy() {
        when(setOperations.members("im:presence:s:u1")).thenReturn(Set.of(bridge.getInstanceId()));
        when(valueOperations.get("im:presence:u1")).thenReturn("remote-abc");

        Set<String> remotes = bridge.remoteInstancesOf("u1");
        assertEquals(Set.of("remote-abc"), remotes);
    }

    @Test
    void publishToRemoteIfPresentBroadcastsWhenRemoteExists() {
        when(setOperations.members("im:presence:s:u1")).thenReturn(Set.of("remote-a", "remote-b"));
        when(stringRedisTemplate.convertAndSend(eq(ImClusterPushBridge.CLUSTER_CHANNEL), anyString())).thenReturn(1L);

        boolean ok = bridge.publishToRemoteIfPresent("u1", Map.of("type", "chat"));
        assertTrue(ok);
        verify(stringRedisTemplate).convertAndSend(eq(ImClusterPushBridge.CLUSTER_CHANNEL), contains("remote-a"));
    }

    @Test
    void publishSkippedWhenNoRemotePresence() {
        when(setOperations.members("im:presence:s:u1")).thenReturn(Set.of(bridge.getInstanceId()));
        when(valueOperations.get("im:presence:u1")).thenReturn(null);

        assertFalse(bridge.publishToRemoteIfPresent("u1", Map.of("type", "chat")));
        verify(stringRedisTemplate, never()).convertAndSend(anyString(), anyString());
    }

    @Test
    void onMessageDeliversOnlyWhenTargetMatches() throws Exception {
        AtomicBoolean delivered = new AtomicBoolean(false);
        bridge.setLocalDeliverer((uid, payload) -> delivered.set(true));

        String body = """
                {"origin":"other","userId":"u1","targets":"%s","payload":{"type":"chat"}}
                """.formatted(bridge.getInstanceId());

        org.springframework.data.redis.connection.Message message =
                new org.springframework.data.redis.connection.DefaultMessage(
                        ImClusterPushBridge.CLUSTER_CHANNEL.getBytes(),
                        body.getBytes());

        bridge.onMessage(message, null);
        assertTrue(delivered.get());
    }

    @Test
    void onMessageSkipsWhenTargetNotSelf() {
        AtomicBoolean delivered = new AtomicBoolean(false);
        bridge.setLocalDeliverer((uid, payload) -> delivered.set(true));

        String body = """
                {"origin":"other","userId":"u1","targets":"not-me","payload":{"type":"chat"}}
                """;
        org.springframework.data.redis.connection.Message message =
                new org.springframework.data.redis.connection.DefaultMessage(
                        ImClusterPushBridge.CLUSTER_CHANNEL.getBytes(),
                        body.getBytes());

        bridge.onMessage(message, null);
        assertFalse(delivered.get());
    }
}
