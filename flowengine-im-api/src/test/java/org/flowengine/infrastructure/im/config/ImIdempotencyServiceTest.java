package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 幂等服务单元测试：SETNX 语义与统一前缀 + Aspect 门面（空 key 拒绝 / Redis fail-open 本地兜底）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImIdempotencyServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private ImIdempotencyService service;

    @BeforeEach
    void setUp() {
        // lenient：空 key / release / generateKey 用例不经过 opsForValue
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new ImIdempotencyService(redisTemplate);
    }

    @Test
    void blankKeyAllowsProcessing() {
        assertTrue(service.tryAcquire(null));
        assertTrue(service.tryAcquire("  "));
        verifyNoInteractions(valueOperations);
    }

    @Test
    void firstAcquireSucceeds() {
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(true);
        assertTrue(service.tryAcquire("cid-1"));
        ArgumentCaptor<String> keyCap = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).setIfAbsent(keyCap.capture(), eq("1"), any(Duration.class));
        assertEquals(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "cid-1", keyCap.getValue());
    }

    @Test
    void duplicateAcquireRejected() {
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(false);
        assertFalse(service.tryAcquire("cid-dup"));
    }

    @Test
    void redisFailureFailOpen() {
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class)))
                .thenThrow(new RuntimeException("redis down"));
        assertTrue(service.tryAcquire("cid-fail"));
    }

    @Test
    void releaseDeletesKey() {
        service.release("cid-rel");
        verify(redisTemplate).delete(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "cid-rel");
    }

    @Test
    void blankKeyRejectedForAspectEntry() {
        assertFalse(service.tryAcquire(null, 60));
        assertFalse(service.tryAcquire("  ", 60));
        verifyNoInteractions(valueOperations);
    }

    @Test
    void aspectEntryRedisHeldAcquires() {
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(true);
        when(redisTemplate.hasKey(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "k1")).thenReturn(true);
        assertTrue(service.tryAcquire("k1", 60));
        assertTrue(service.isProcessed("k1"));
    }

    @Test
    void aspectEntryRedisDuplicateRejected() {
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(false);
        assertFalse(service.tryAcquire("k2", 60));
    }

    @Test
    void aspectEntryRedisFailOpenUsesLocalFallback() {
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class)))
                .thenReturn(true);
        when(redisTemplate.hasKey(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "k3")).thenReturn(false);

        assertTrue(service.tryAcquire("k3", 60));
        assertFalse(service.tryAcquire("k3", 60));
        assertTrue(service.isProcessed("k3"));
    }

    @Test
    void aspectEntryKeyGeneration() {
        String key = service.generateKey("u1", "s1", "m1", "d1");
        assertEquals("idempotent:u1:s1:m1:d1", key);
    }
}