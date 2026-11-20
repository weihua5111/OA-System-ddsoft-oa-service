package org.flowengine.indicator.application.support;

import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261115-chenweihua
 * 缓存支撑单测（审计整改 M2：失效延迟到事务提交后；§7.5 缓存探针）。
 *
 * <p>事务时序用 Spring 真实 TransactionSynchronizationManager（纯 ThreadLocal，不起容器）：
 * initSynchronization 模拟事务活跃，手动触发 afterCommit/afterCompletion 验证「提交才删、回滚不删」。
 * 这正是 M2 的缺陷复现口径——旧实现在事务内立即删，并发读会回填旧值。</p>
 */
@Tag("local")
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@DisplayName("缓存支撑（审计整改 M2 事务感知失效＋探针）")
class IndCacheSupportTest {

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOps;
    @InjectMocks
    private IndCacheSupport support;

    @AfterEach
    void cleanSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("无事务：失效立即执行")
    void evictWithoutTransactionDeletesImmediately() {
        support.evict(IndCacheSupport.HOME_KEY);
        verify(redis).delete(List.of(IndCacheSupport.HOME_KEY));
    }

    @Test
    @DisplayName("M2：事务内失效延迟到 afterCommit 才执行")
    void evictInTransactionDefersUntilAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        support.evictHomeCache();
        // 事务未提交：不得删缓存（旧实现此处已删，并发读会回填旧值）
        verify(redis, never()).delete(anyCollection());
        List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
        assertEquals(1, syncs.size());
        syncs.forEach(TransactionSynchronization::afterCommit);
        verify(redis).delete(List.of(IndCacheSupport.HOME_KEY));
    }

    @Test
    @DisplayName("M2：事务回滚不失效（数据没变缓存也不动）")
    void rollbackDoesNotEvict() {
        TransactionSynchronizationManager.initSynchronization();
        support.evictHomeCache();
        TransactionSynchronizationManager.getSynchronizations()
            .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        verify(redis, never()).delete(anyCollection());
    }

    @Test
    @DisplayName("M2：组合失效（精确＋模式）整体延迟到提交后")
    void evictIndicatorCachesDefersInTransaction() {
        TransactionSynchronizationManager.initSynchronization();
        support.evictIndicatorCaches("I01");
        verify(redis, never()).delete(anyCollection());
        verify(redis, never()).scan(any(ScanOptions.class));

        @SuppressWarnings("unchecked")
        Cursor<String> cursor = mock(Cursor.class);
        when(cursor.hasNext()).thenReturn(true, false);
        when(cursor.next()).thenReturn("ind:units:I01:GD");
        when(redis.scan(any(ScanOptions.class))).thenReturn(cursor);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(redis).delete(List.of(IndCacheSupport.seriesKey("I01"), IndCacheSupport.ALERT_META_KEY, IndCacheSupport.HOME_KEY));
        verify(redis).delete(List.of("ind:units:I01:GD"));
    }

    @Test
    @DisplayName("模式失效：SCAN 渐进遍历后批量删")
    void evictPatternScansAndDeletes() {
        @SuppressWarnings("unchecked")
        Cursor<String> cursor = mock(Cursor.class);
        when(cursor.hasNext()).thenReturn(true, true, false);
        when(cursor.next()).thenReturn("ind:units:I01:GD", "ind:units:I01:GX");
        when(redis.scan(any(ScanOptions.class))).thenReturn(cursor);
        support.evictPattern("ind:units:I01:*");
        verify(redis).delete(List.of("ind:units:I01:GD", "ind:units:I01:GX"));
    }

    @Test
    @DisplayName("探针：写-读-删往返成功返回 true（随机 key，TTL 5 分钟）")
    void probeRoundTripTrue() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn("1");
        assertTrue(support.probe());
        verify(valueOps).set(anyString(), eq("1"), eq(Duration.ofMinutes(5)));
        verify(redis).delete(anyString());
    }

    @Test
    @DisplayName("探针：读回不符返回 false")
    void probeReadMismatchFalse() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn(null);
        assertFalse(support.probe());
    }

    @Test
    @DisplayName("探针：Redis 异常返回 false 不抛出")
    void probeExceptionFalse() {
        when(redis.opsForValue()).thenReturn(valueOps);
        doThrow(new RuntimeException("redis down")).when(valueOps).set(anyString(), anyString(), any(Duration.class));
        assertFalse(support.probe());
    }

    @Test
    @DisplayName("读缓存：JSON 解码回模型；异常按 miss 回源")
    void getDecodesJsonAndFailureIsMiss() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("k")).thenReturn("{\"total\":1872}");
        IndHomeSummary s = support.get("k", IndHomeSummary.class);
        assertEquals(1872, s.getTotal().intValue());
        when(valueOps.get("bad")).thenThrow(new RuntimeException("decode boom"));
        assertNull(support.get("bad", IndHomeSummary.class));
    }

    @Test
    @DisplayName("写缓存：私有 JSON＋TTL 5 分钟")
    void putWritesWithTtl() {
        lenient().when(redis.opsForValue()).thenReturn(valueOps);
        IndHomeSummary s = new IndHomeSummary();
        s.setTotal(1872);
        support.put("k2", s);
        verify(valueOps).set(eq("k2"), contains("\"total\":1872"), eq(Duration.ofMinutes(5)));
    }
}