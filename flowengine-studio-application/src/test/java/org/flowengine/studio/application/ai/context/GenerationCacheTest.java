package org.flowengine.studio.application.ai.context;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP1：生成缓存（默认关闭 / 租户与项目隔离 / TTL 过期 / 容量淘汰）单测。 */
@Tag("local")
class GenerationCacheTest {

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advanceSeconds(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void disabledByDefaultIsNoOp() {
        ContextProperties properties = new ContextProperties();
        assertFalse(properties.isCacheEnabled(), "默认关闭缓存");
        GenerationCache cache = new GenerationCache(properties);
        assertFalse(cache.enabled());
        cache.put("tenant-A", 1L, "summary", "指令", "v1@tag", "payload");
        assertEquals(0, cache.size());
        assertTrue(cache.get("tenant-A", 1L, "summary", "指令", "v1@tag").isEmpty());
    }

    @Test
    void keyIncludesTenantProjectSummaryInstructionAndPromptVersion() {
        GenerationCache cache = new GenerationCache(true, 60, 16, Clock.systemUTC());
        GenerationCache.CacheKey base = cache.key("tenant-A", 7L, "summary", "做一个列表页", "v1@abc");
        assertEquals(64, base.value().length());
        assertEquals("tenant-A", base.tenantId());
        assertEquals(7L, base.projectId());
        assertEquals("v1@abc", base.promptVersionTag());
        assertEquals(base, cache.key("tenant-A", 7L, "summary", "做一个列表页", "v1@abc"), "同参数 key 确定");
        assertNotEquals(base.value(), cache.key("tenant-B", 7L, "summary", "做一个列表页", "v1@abc").value(), "租户不同 key 不同");
        assertNotEquals(base.value(), cache.key("tenant-A", 8L, "summary", "做一个列表页", "v1@abc").value(), "项目不同 key 不同");
        assertNotEquals(base.value(), cache.key("tenant-A", 7L, "summary2", "做一个列表页", "v1@abc").value(), "摘要不同 key 不同");
        assertNotEquals(base.value(), cache.key("tenant-A", 7L, "summary", "做一个详情页", "v1@abc").value(), "指令不同 key 不同");
        assertNotEquals(base.value(), cache.key("tenant-A", 7L, "summary", "做一个列表页", "v2@def").value(), "提示词版本不同 key 不同");
        // 长度前缀编码避免字段拼接歧义
        assertNotEquals(cache.key("t", 1L, "ab", "c", "v").value(),
                cache.key("t", 1L, "a", "bc", "v").value());
        assertThrows(IllegalArgumentException.class, () -> cache.key(null, 1L, "s", "i", "v"));
        assertThrows(IllegalArgumentException.class, () -> cache.key("  ", 1L, "s", "i", "v"));
        assertThrows(IllegalArgumentException.class, () -> cache.get("", 1L, "s", "i", "v"));
    }

    @Test
    void hitAndTenantProjectIsolation() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-27T10:00:00Z"));
        GenerationCache cache = new GenerationCache(true, 60, 16, clock);
        cache.put("tenant-A", 7L, "summary", "做一个列表页", "v1@abc", "{\"nodes\":[]}");
        Optional<GenerationCache.CachedGeneration> hit = cache.get("tenant-A", 7L, "summary", "做一个列表页", "v1@abc");
        assertTrue(hit.isPresent());
        assertEquals("{\"nodes\":[]}", hit.get().payload());
        assertEquals("tenant-A", hit.get().tenantId());
        assertEquals(7L, hit.get().projectId());
        assertEquals(1, cache.size());

        assertTrue(cache.get("tenant-B", 7L, "summary", "做一个列表页", "v1@abc").isEmpty(),
                "跨租户不得命中（缓存不得返回越权数据）");
        assertTrue(cache.get("tenant-A", 8L, "summary", "做一个列表页", "v1@abc").isEmpty(),
                "跨项目不得命中");
        assertTrue(cache.get("tenant-A", 7L, "summary", "做一个列表页", "v2@def").isEmpty(),
                "提示词版本不同不得命中");
        assertTrue(cache.get("tenant-A", 7L, "other", "做一个列表页", "v1@abc").isEmpty());
        assertTrue(cache.get("tenant-A", 7L, "summary", "别的指令", "v1@abc").isEmpty());
        assertTrue(cache.get("tenant-A", 7L, "summary", "做一个列表页", null).isEmpty(),
                "promptVersionTag 不同不得命中");
    }

    @Test
    void entriesExpireAfterTtl() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-27T10:00:00Z"));
        GenerationCache cache = new GenerationCache(true, 60, 16, clock);
        cache.put("tenant-A", 1L, "summary", "指令", "v1@abc", "payload");
        clock.advanceSeconds(59);
        assertTrue(cache.get("tenant-A", 1L, "summary", "指令", "v1@abc").isPresent(), "TTL 内命中");
        clock.advanceSeconds(1);
        assertTrue(cache.get("tenant-A", 1L, "summary", "指令", "v1@abc").isEmpty(), "到期即失效");
        assertEquals(0, cache.size());

        GenerationCache zeroTtl = new GenerationCache(true, 0, 16, clock);
        zeroTtl.put("tenant-A", 1L, "summary", "指令", "v1@abc", "payload");
        assertEquals(0, zeroTtl.size(), "TTL<=0 不缓存");
    }

    @Test
    void evictsOldestWhenCapacityExceeded() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC);
        GenerationCache cache = new GenerationCache(true, 60, 2, clock);
        GenerationCache.CacheKey k1 = cache.key("tenant-A", 1L, "s1", "i1", "v1");
        GenerationCache.CacheKey k2 = cache.key("tenant-A", 1L, "s2", "i2", "v1");
        cache.put("tenant-A", 1L, "s1", "i1", "v1", "p1");
        cache.put("tenant-A", 1L, "s2", "i2", "v1", "p2");
        assertEquals(2, cache.size());
        cache.put("tenant-A", 1L, "s3", "i3", "v1", "p3");
        assertEquals(2, cache.size(), "容量上限必须生效");
        assertTrue(cache.get("tenant-A", 1L, "s3", "i3", "v1").isPresent(), "新条目应保留");
        String evicted = k1.value().compareTo(k2.value()) <= 0 ? "s1" : "s2";
        String kept = evicted.equals("s1") ? "s2" : "s1";
        assertTrue(cache.get("tenant-A", 1L, evicted, evicted.equals("s1") ? "i1" : "i2", "v1").isEmpty(),
                "到期时间相同按 key 字典序淘汰最小者");
        assertTrue(cache.get("tenant-A", 1L, kept, kept.equals("s1") ? "i1" : "i2", "v1").isPresent());

        GenerationCache zeroCap = new GenerationCache(true, 60, 0, clock);
        zeroCap.put("tenant-A", 1L, "s", "i", "v1", "p");
        assertEquals(0, zeroCap.size(), "容量 0 不缓存");

        cache.clear();
        assertEquals(0, cache.size());
    }

    @Test
    void nullPayloadIsNotCached() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-27T10:00:00Z"));
        GenerationCache cache = new GenerationCache(true, 60, 4, clock);
        cache.put("tenant-A", 1L, "summary", "指令", "v1", null);
        assertEquals(0, cache.size());
        assertTrue(cache.get("tenant-A", 1L, "summary", "指令", "v1").isEmpty());
    }
}
