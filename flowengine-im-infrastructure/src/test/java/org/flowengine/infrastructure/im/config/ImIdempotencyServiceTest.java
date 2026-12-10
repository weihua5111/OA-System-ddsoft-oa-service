package org.flowengine.infrastructure.im.config;

import org.flowengine.common.idempotent.IdempotentSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 幂等服务单元测试：统一前缀 + 向共享锁原语传 fail-open 策略 + Aspect 门面（空 key 拒绝 / 本地兜底）。
 *
 * <p>SETNX 本身的行为由 {@code common-idempotent} 侧测试覆盖；本测试锁的是
 * im 这一层不该丢的东西：键前缀、空 key 口径、Redis 故障时的放行取向、
 * 以及放行之后的单机本地兜底。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImIdempotencyServiceTest {

    @Mock
    private IdempotentSupport idempotentSupport;

    private ImIdempotencyService service;

    @BeforeEach
    void setUp() {
        // lenient：空 key / release / generateKey 用例不触碰共享原语
        lenient().when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean()))
                .thenReturn(true);
        service = new ImIdempotencyService(idempotentSupport);
    }

    @Test
    void blankKeyAllowsProcessing() {
        assertTrue(service.tryAcquire(null));
        assertTrue(service.tryAcquire("  "));
        verifyNoInteractions(idempotentSupport);
    }

    @Test
    void firstAcquireSucceeds() {
        assertTrue(service.tryAcquire("cid-1"));
        ArgumentCaptor<String> keyCap = ArgumentCaptor.forClass(String.class);
        verify(idempotentSupport).tryAcquire(keyCap.capture(), any(Duration.class), eq(true));
        assertEquals(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "cid-1", keyCap.getValue());
    }

    @Test
    void duplicateAcquireRejected() {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean()))
                .thenReturn(false);
        assertFalse(service.tryAcquire("cid-dup"));
    }

    /**
     * im 这一层的既有口径是「Redis 不可用先放行，靠 DB UNIQUE 兜底」，
     * 因此必须显式向共享原语传 failOpen=true。传成 false 会让消息主链路在
     * Redis 抖动时整体报错——这条断言就是防这个回退的。
     */
    @Test
    void acquireAlwaysRequestsFailOpenPolicy() {
        service.tryAcquire("cid-fail", Duration.ofMinutes(1));
        service.tryAcquire("cid-fail2", 60L);
        verify(idempotentSupport).tryAcquire(
                eq(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "cid-fail"), any(Duration.class), eq(true));
    }

    @Test
    void releaseDeletesKey() {
        service.release("cid-rel");
        verify(idempotentSupport).release(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "cid-rel");
    }

    @Test
    void blankKeyRejectedForAspectEntry() {
        assertFalse(service.tryAcquire(null, 60));
        assertFalse(service.tryAcquire("  ", 60));
        verifyNoInteractions(idempotentSupport);
    }

    @Test
    void aspectEntryRedisHeldAcquires() {
        when(idempotentSupport.peek(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "k1")).thenReturn("1");
        assertTrue(service.tryAcquire("k1", 60));
        assertTrue(service.isProcessed("k1"));
    }

    @Test
    void aspectEntryRedisDuplicateRejected() {
        when(idempotentSupport.tryAcquire(anyString(), any(Duration.class), anyBoolean()))
                .thenReturn(false);
        assertFalse(service.tryAcquire("k2", 60));
    }

    /**
     * 原语返回「已占位」但实际键不在（Redis fail-open 的等价场景）时，
     * 第二次请求必须由本地兜底挡住，否则重复消息会直接落到 DB。
     */
    @Test
    void aspectEntryFailOpenUsesLocalFallback() {
        when(idempotentSupport.peek(ImIdempotencyService.IDEMPOTENCY_KEY_PREFIX + "k3")).thenReturn(null);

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