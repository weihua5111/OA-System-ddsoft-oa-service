package org.flowengine.application.im.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import org.flowengine.application.im.dto.HotspotCacheDTO;
import org.flowengine.im.domain.model.row.ImHotspotCache;
import org.flowengine.im.domain.repository.ImHotspotCacheRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ImHotspotCacheService 行为锁定测试（第二十三波 im9e 批次3 收口端口化前口径）。
 *
 * <p>锁定要点：L1/L2/DB 三级读取回落链与回填顺序；命中计数满 10 触发
 * incrementHitCount 并清零（第 11 次不再触发）；markAsHotspot/refreshRedisTTL/
 * persistAccessCounts/cleanupExpiredHotspots 对 DataAccessException 一律吞掉走 warn；
 * put 的 Redis TTL=30 分钟；saveToDatabase 走端口 create() 工厂且 quickAppId 口径为
 * UUID 字符串、expire=lastAccess+30min；convertToDTO 的东八区 epoch 毫秒换算与
 * hitCount 拆箱；cleanup 中 evict(cacheType, po.getCacheKey()) 的既有双前缀口径
 * （存量怪癖只报不修，测试原样锁住）。</p>
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class ImHotspotCacheServiceTest {

    @Mock
    private ImHotspotCacheRepository hotspotRepository;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private Cache<String, Object> hotspotCache;

    private ImHotspotCacheService service;

    @BeforeEach
    void setUp() {
        service = new ImHotspotCacheService(hotspotRepository, redisTemplate, hotspotCache);
    }

    /** 行结构测试替身：字段口径与 ImHotspotCachePO 一致。 */
    private static final class TestRow implements ImHotspotCache {
        private String hotspotId, cacheKey, cacheValue, cacheType;
        private Long hitCount;
        private LocalDateTime lastAccessTime, expireTime;

        public String getHotspotId() { return hotspotId; }
        public void setHotspotId(String v) { hotspotId = v; }
        public String getCacheKey() { return cacheKey; }
        public void setCacheKey(String v) { cacheKey = v; }
        public String getCacheValue() { return cacheValue; }
        public void setCacheValue(String v) { cacheValue = v; }
        public String getCacheType() { return cacheType; }
        public void setCacheType(String v) { cacheType = v; }
        public Long getHitCount() { return hitCount; }
        public void setHitCount(Long v) { hitCount = v; }
        public LocalDateTime getLastAccessTime() { return lastAccessTime; }
        public void setLastAccessTime(LocalDateTime v) { lastAccessTime = v; }
        public LocalDateTime getExpireTime() { return expireTime; }
        public void setExpireTime(LocalDateTime v) { expireTime = v; }
    }

    private TestRow row(String key, String value, String type, Long hits) {
        TestRow r = new TestRow();
        r.setHotspotId("h-1");
        r.setCacheKey(key);
        r.setCacheValue(value);
        r.setCacheType(type);
        r.setHitCount(hits);
        return r;
    }

    @Test
    void L1命中直接返回且不触DB与Redis() {
        when(hotspotCache.getIfPresent("im:hotspot:reply:k1")).thenReturn("v1");

        assertEquals("v1", service.get("reply", "k1"));

        verify(redisTemplate, never()).opsForValue();
        verify(hotspotRepository, never()).selectByFullKey(anyString(), anyString());
    }

    @Test
    void L2命中回填L1并续期DB的TTL() {
        when(hotspotCache.getIfPresent("im:hotspot:tip:k2")).thenReturn(null);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("im:hotspot:tip:k2")).thenReturn("v2");

        assertEquals("v2", service.get("tip", "k2"));

        verify(hotspotCache).put("im:hotspot:tip:k2", "v2");
        verify(hotspotRepository).refreshHotspotTTL("im:hotspot:tip:k2");
    }

    @Test
    void L2续期遇数据库访问异常吞掉仍返回L2值() {
        when(hotspotCache.getIfPresent(anyString())).thenReturn(null);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn("v2");
        when(hotspotRepository.refreshHotspotTTL(anyString()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertEquals("v2", service.get("tip", "k2"));
    }

    @Test
    void DB命中经put回填L1与Redis并返回cacheValue() {
        when(hotspotCache.getIfPresent("im:hotspot:welcome:k3")).thenReturn(null);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("im:hotspot:welcome:k3")).thenReturn(null);
        when(hotspotRepository.selectByFullKey("welcome", "im:hotspot:welcome:k3"))
                .thenReturn(row("im:hotspot:welcome:k3", "v3", "welcome", 0L));

        assertEquals("v3", service.get("welcome", "k3"));

        verify(hotspotCache).put("im:hotspot:welcome:k3", "v3");
        verify(valueOperations).set("im:hotspot:welcome:k3", "v3", 30L, TimeUnit.MINUTES);
    }

    @Test
    void 三级全未命中返回null() {
        when(hotspotCache.getIfPresent(anyString())).thenReturn(null);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        when(hotspotRepository.selectByFullKey("reply", "im:hotspot:reply:miss")).thenReturn(null);

        assertNull(service.get("reply", "miss"));
    }

    @Test
    void 满十次命中触发incrementHitCount并清零() {
        when(hotspotCache.getIfPresent("im:hotspot:reply:k9")).thenReturn("v");
        when(hotspotRepository.incrementHitCount("im:hotspot:reply:k9")).thenReturn(1);

        for (int i = 0; i < 11; i++) {
            service.get("reply", "k9");
        }

        // 第 10 次触发标记后计数清零，第 11 次不再触发（既有节流口径）
        verify(hotspotRepository, times(1)).incrementHitCount("im:hotspot:reply:k9");
    }

    @Test
    void 标记热点遇数据库访问异常吞掉不影响返回() {
        when(hotspotCache.getIfPresent(anyString())).thenReturn("v");
        when(hotspotRepository.incrementHitCount(anyString()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        for (int i = 0; i < 10; i++) {
            assertEquals("v", service.get("reply", "k10"));
        }
    }

    @Test
    void put写L1与Redis三十分钟TTL() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        service.put("tip", "p1", "v");

        verify(hotspotCache).put("im:hotspot:tip:p1", "v");
        verify(valueOperations).set("im:hotspot:tip:p1", "v", 30L, TimeUnit.MINUTES);
    }

    @Test
    void put的Redis连接失败吞掉但L1仍写入() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        org.mockito.Mockito.doThrow(new RedisConnectionFailureException("conn down"))
                .when(valueOperations).set(anyString(), any(), anyLong(), any(TimeUnit.class));

        service.put("tip", "p2", "v");

        verify(hotspotCache).put("im:hotspot:tip:p2", "v");
    }

    @Test
    void evict三连失效并删除DB行() {
        service.evict("welcome", "e1");

        verify(hotspotCache).invalidate("im:hotspot:welcome:e1");
        verify(redisTemplate).delete("im:hotspot:welcome:e1");
        verify(hotspotRepository).deleteByFullKey("im:hotspot:welcome:e1");
    }

    @Test
    void saveToDatabase经工厂构造并全字段落值后insert() {
        TestRow created = new TestRow();
        when(hotspotRepository.create()).thenReturn(created);

        service.saveToDatabase("reply", "s1", "v9");

        ArgumentCaptor<ImHotspotCache> captor = ArgumentCaptor.forClass(ImHotspotCache.class);
        verify(hotspotRepository).insert(captor.capture());
        assertSame(created, captor.getValue());
        assertEquals("im:hotspot:reply:s1", created.getCacheKey());
        assertEquals("v9", created.getCacheValue());
        assertEquals("reply", created.getCacheType());
        assertEquals(0L, created.getHitCount());
        assertNotNull(created.getHotspotId());
        assertTrue(created.getHotspotId().contains("-"), "hotspotId 应为 UUID 字符串口径");
        assertNotNull(created.getLastAccessTime());
        assertEquals(created.getLastAccessTime().plusMinutes(30), created.getExpireTime());
    }

    private static void assertSame(Object expected, Object actual) {
        org.junit.jupiter.api.Assertions.assertSame(expected, actual);
    }

    @Test
    void getHotspots按东八区换算epoch毫秒并保留拆箱口径() {
        TestRow r = row("im:hotspot:reply:g1", "v", "reply", 5L);
        r.setLastAccessTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        r.setExpireTime(LocalDateTime.of(2026, 1, 1, 0, 30));
        when(hotspotRepository.selectHotspotsByType("reply", 20)).thenReturn(List.of(r));

        List<HotspotCacheDTO> dtos = service.getHotspots("reply", 20);

        assertEquals(1, dtos.size());
        HotspotCacheDTO dto = dtos.get(0);
        assertEquals("h-1", dto.hotspotId());
        assertEquals("im:hotspot:reply:g1", dto.cacheKey());
        assertEquals(5L, dto.hitCount());
        // 2026-01-01T00:00+08:00 = 2025-12-31T16:00Z = 1767196800000ms
        assertEquals(1767196800000L, dto.lastAccessTime());
        assertEquals(1767198600000L, dto.expireTime());
    }

    @Test
    void getHotspots时间字段为null时DTO保持null() {
        TestRow r = row("k", "v", "tip", 1L);
        when(hotspotRepository.selectHotspotsByType("tip", 10)).thenReturn(List.of(r));

        HotspotCacheDTO dto = service.getHotspots("tip", 10).get(0);

        assertNull(dto.lastAccessTime());
        assertNull(dto.expireTime());
    }

    @Test
    void getStats透出caffeine统计与计数器条目数() {
        CacheStats stats = mock(CacheStats.class);
        when(hotspotCache.stats()).thenReturn(stats);
        when(stats.hitCount()).thenReturn(100L);
        when(stats.hitRate()).thenReturn(0.5d);
        when(stats.evictionCount()).thenReturn(2L);
        when(hotspotCache.estimatedSize()).thenReturn(7L);
        when(hotspotCache.getIfPresent("im:hotspot:reply:st1")).thenReturn("v");
        service.get("reply", "st1");

        Map<String, Object> result = service.getStats();

        assertEquals(1, result.get("accessCounters"));
        @SuppressWarnings("unchecked")
        Map<String, Object> caffeine = (Map<String, Object>) result.get("caffeine");
        assertEquals(7L, caffeine.get("size"));
        assertEquals(100L, caffeine.get("hitCount"));
        assertEquals("50.00%", caffeine.get("hitRate"));
        assertEquals(2L, caffeine.get("evictionCount"));
    }

    @Test
    void 清理过期热点对未达阈值条目走evict双前缀既有口径() {
        // 先经 get 建一条计数为 2 的内存计数（低于阈值 10 → 走 evict 分支）
        when(hotspotCache.getIfPresent("im:hotspot:reply:k1")).thenReturn("v");
        service.get("reply", "k1");
        service.get("reply", "k1");

        TestRow expiring = row("im:hotspot:reply:k1", "v", "reply", 2L);
        when(hotspotRepository.selectExpiringSoon(5)).thenReturn(List.of(expiring));

        service.cleanupExpiredHotspots();

        // 存量口径：evict(cacheType, po.getCacheKey()) 再拼一次前缀成双前缀键，只报不修
        verify(hotspotCache).invalidate("im:hotspot:reply:im:hotspot:reply:k1");
        verify(hotspotRepository).deleteByFullKey("im:hotspot:reply:im:hotspot:reply:k1");
        verify(hotspotRepository, never()).refreshHotspotTTL(anyString());
    }

    @Test
    void 清理过期热点对无计数条目同样走evict() {
        TestRow expiring = row("im:hotspot:tip:ghost", "v", "tip", 0L);
        when(hotspotRepository.selectExpiringSoon(5)).thenReturn(List.of(expiring));

        service.cleanupExpiredHotspots();

        verify(hotspotCache).invalidate("im:hotspot:tip:im:hotspot:tip:ghost");
    }

    @Test
    void 清理遇数据库访问异常吞掉() {
        when(hotspotRepository.selectExpiringSoon(5))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        service.cleanupExpiredHotspots();

        verify(hotspotCache, never()).invalidate(anyString());
    }

    @Test
    void 持久化访问计数仅对大于零的条目触发incrementHitCount() {
        when(hotspotCache.getIfPresent(anyString())).thenReturn("v");
        when(hotspotRepository.incrementHitCount(anyString())).thenReturn(1);
        service.get("reply", "pc1");
        service.get("reply", "pc1");
        service.get("tip", "pc2");

        service.persistAccessCounts();

        verify(hotspotRepository).incrementHitCount(eq("im:hotspot:reply:pc1"));
        verify(hotspotRepository).incrementHitCount(eq("im:hotspot:tip:pc2"));
    }

    @Test
    void 持久化后满阈值清零的条目跳过写入() {
        when(hotspotCache.getIfPresent(anyString())).thenReturn("v");
        when(hotspotRepository.incrementHitCount(anyString())).thenReturn(1);
        for (int i = 0; i < 10; i++) {
            service.get("reply", "pz"); // 第 10 次触发标记并清零 → 计数为 0
        }

        service.persistAccessCounts();

        // 阈值标记与持久化各一次：persist 对 count==0 条目不再调用
        verify(hotspotRepository, times(1)).incrementHitCount("im:hotspot:reply:pz");
    }

    @Test
    void 持久化遇数据库访问异常吞掉() {
        when(hotspotCache.getIfPresent(anyString())).thenReturn("v");
        service.get("reply", "pe");
        when(hotspotRepository.incrementHitCount(anyString()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        service.persistAccessCounts();

        verify(hotspotRepository).incrementHitCount("im:hotspot:reply:pe");
    }
}
