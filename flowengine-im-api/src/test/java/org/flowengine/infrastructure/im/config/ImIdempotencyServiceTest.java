package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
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
 * 幂等服务单元测试：SETNX 语义与统一前缀。
 */
@ExtendWith(MockitoExtension.class)
class ImIdempotencyServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private ImIdempotencyService service;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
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
}
