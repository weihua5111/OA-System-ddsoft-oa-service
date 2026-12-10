package org.flowengine.common.idempotent;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 幂等锁原语测试：锁住「策略位」而不是 Redisson 的行为。
 *
 * <p>各域收敛到这一份实现后，唯一还能决定成败语义的就是调用方传进来的
 * {@code failOpenOnRedisError}。这个参数写错，Redis 抖动时要么整条链路 500、
 * 要么放开重复处理，都属于线上事故，所以逐条钉住。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class RedissonIdempotentSupportTest {

    @Mock
    private RedissonClient redissonClient;

    @Mock
    private RBucket<String> bucket;

    private IdempotentSupport support(RedissonClient client) {
        return new RedissonIdempotentSupport(client);
    }

    @Test
    void blankKeyNeverAcquires() {
        IdempotentSupport s = support(redissonClient);
        assertFalse(s.tryAcquire(null, Duration.ofSeconds(1), true));
        assertFalse(s.tryAcquire("  ", Duration.ofSeconds(1), true));
        verifyNoInteractions(redissonClient);
    }

    @Test
    void firstAcquireWins() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.setIfAbsent(eq("1"), any(Duration.class))).thenReturn(true);
        assertTrue(support(redissonClient).tryAcquire("idempotent:k1", Duration.ofSeconds(30), false));
    }

    @Test
    void duplicateAcquireLoses() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.setIfAbsent(eq("1"), any(Duration.class))).thenReturn(false);
        assertFalse(support(redissonClient).tryAcquire("idempotent:k1", Duration.ofSeconds(30), true));
    }

    /** 不带 TTL 的键会永久留在 Redis 里，属于运维事故；这里确认传了 Duration 才走带 TTL 的重载。 */
    @Test
    void nullTtlUsesNoExpiryOverload() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.setIfAbsent("1")).thenReturn(true);
        assertTrue(support(redissonClient).tryAcquire("idempotent:k2", null, false));
        verify(bucket).setIfAbsent("1");
    }

    /**
     * failOpen=true：Redis 抖动时放行。消息去重这类链路选它——
     * 挡住重复不如保证能发出去，重复由 DB 唯一约束兜底。
     */
    @Test
    void failOpenReturnsTrueOnError() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.setIfAbsent(eq("1"), any(Duration.class))).thenThrow(new IllegalStateException("redis down"));
        assertTrue(support(redissonClient).tryAcquire("idempotent:k3", Duration.ofSeconds(60), true));
    }

    /**
     * failOpen=false：Redis 抖动时上抛。审批提交这类链路选它——
     * 宁可 500 也不能让同一次提交被执行两次。
     */
    @Test
    void failClosedPropagatesError() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.setIfAbsent(eq("1"), any(Duration.class))).thenThrow(new IllegalStateException("redis down"));
        assertThrows(IllegalStateException.class,
                () -> support(redissonClient).tryAcquire("idempotent:k4", Duration.ofSeconds(60), false));
    }

    @Test
    void missingClientFallsBackToPolicy() {
        IdempotentSupport s = support(null);
        assertTrue(s.tryAcquire("idempotent:k5", Duration.ofSeconds(1), true));
        assertFalse(s.tryAcquire("idempotent:k5", Duration.ofSeconds(1), false));
    }

    @Test
    void readFailureLooksLikeMissingKey() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.get()).thenThrow(new IllegalStateException("redis down"));
        assertNull(support(redissonClient).peek("idempotent:k6"));
    }

    @Test
    void putResultCarriesTtl() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        support(redissonClient).putResult("idempotent:result:k7", "ok", Duration.ofHours(24));
        verify(bucket).set("ok", Duration.ofHours(24));
    }

    /** 释放失败不能把业务异常盖掉，也不能让调用方以为回滚没做完。 */
    @Test
    void releaseSwallowsDeleteFailure() {
        when(redissonClient.<String>getBucket(anyString(), any())).thenReturn(bucket);
        when(bucket.delete()).thenThrow(new IllegalStateException("redis down"));
        support(redissonClient).release("idempotent:k8");
        verify(bucket).delete();
    }

    @Test
    void releaseSkipsBlankKey() {
        support(redissonClient).release(" ");
        verifyNoInteractions(redissonClient);
    }

    /** releaseAll 走一次 delete(keys)，逐条删在清理上百个键时是可见的往返差。 */
    @Test
    void releaseAllSkipsBlankEntries() {
        org.redisson.api.RKeys keys = org.mockito.Mockito.mock(org.redisson.api.RKeys.class);
        when(redissonClient.getKeys()).thenReturn(keys);
        support(redissonClient).releaseAll(java.util.List.of("idempotent:a", " ", "idempotent:b"));
        verify(keys).delete(eq("idempotent:a"), eq("idempotent:b"));
        verify(redissonClient, never()).getBucket(anyString());
    }

    @Test
    void releaseAllIgnoresEmptyAndNullInput() {
        IdempotentSupport s = support(redissonClient);
        s.releaseAll(java.util.List.of());
        s.releaseAll(null);
        verifyNoInteractions(redissonClient);
        // 同样的入参在带 client 时也必须安静返回而不是抛异常，否则清理逻辑会把业务异常盖掉
        assertDoesNotThrow(() -> s.releaseAll(java.util.List.of()));
    }
}