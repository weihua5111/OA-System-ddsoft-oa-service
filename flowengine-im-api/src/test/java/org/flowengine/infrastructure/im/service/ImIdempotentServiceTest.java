package org.flowengine.infrastructure.im.service;

import org.flowengine.infrastructure.im.config.ImIdempotencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Aspect 幂等门面：空 key 拒绝 + Redis fail-open 时本地兜底。
 */
@ExtendWith(MockitoExtension.class)
class ImIdempotentServiceTest {

    @Mock
    private ImIdempotencyService idempotencyService;

    private ImIdempotentService service;

    @BeforeEach
    void setUp() {
        service = new ImIdempotentService(idempotencyService);
    }

    @Test
    void blankKeyRejected() {
        assertFalse(service.tryAcquire(null, 60));
        assertFalse(service.tryAcquire("  ", 60));
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void redisHeldAcquires() {
        when(idempotencyService.tryAcquire(eq("k1"), any(Duration.class))).thenReturn(true);
        when(idempotencyService.isHeld("k1")).thenReturn(true);
        assertTrue(service.tryAcquire("k1", 60));
        assertTrue(service.isProcessed("k1"));
    }

    @Test
    void redisDuplicateRejected() {
        when(idempotencyService.tryAcquire(eq("k2"), any(Duration.class))).thenReturn(false);
        assertFalse(service.tryAcquire("k2", 60));
    }

    @Test
    void redisFailOpenUsesLocalFallback() {
        when(idempotencyService.tryAcquire(eq("k3"), any(Duration.class))).thenReturn(true);
        when(idempotencyService.isHeld("k3")).thenReturn(false);

        assertTrue(service.tryAcquire("k3", 60));
        assertFalse(service.tryAcquire("k3", 60));
        assertTrue(service.isProcessed("k3"));
    }
}
