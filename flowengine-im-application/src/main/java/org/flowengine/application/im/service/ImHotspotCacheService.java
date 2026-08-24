package org.flowengine.application.im.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import org.flowengine.application.im.dto.HotspotCacheDTO;
import org.flowengine.infrastructure.im.cache.ImMultiLevelCacheService;
import org.flowengine.infrastructure.im.config.ImCaffeineCacheConfig;
import org.flowengine.infrastructure.im.config.ImRedisConfig;
import org.flowengine.infrastructure.im.mapper.ImHotspotCacheMapper;
import org.flowengine.infrastructure.im.po.ImHotspotCachePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * IM热点缓存服务
 *
 * @author 陈伟华
 * @note 20260401-陈伟华-新增：热点缓存机制
 */
@Service
public class ImHotspotCacheService {
    private static final Logger log = LoggerFactory.getLogger(ImHotspotCacheService.class);

    public static final String CACHE_TYPE_REPLY = "reply";
    public static final String CACHE_TYPE_TIP = "tip";
    public static final String CACHE_TYPE_WELCOME = "welcome";

    private static final int HOTSPOT_HIT_THRESHOLD = 10;
    private static final int HOTSPOT_ACCESS_WINDOW = 60;
    private static final int HOTSPOT_EXPIRE_MINUTES = 30;

    private final ImHotspotCacheMapper hotspotMapper;
    private final ImMultiLevelCacheService multiLevelCacheService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final Cache<String, Object> hotspotCache;
    private final ObjectMapper objectMapper;

    private final Map<String, AccessCounter> accessCounters = new ConcurrentHashMap<>();

    public ImHotspotCacheService(
            ImHotspotCacheMapper hotspotMapper,
            ImMultiLevelCacheService multiLevelCacheService,
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            @Qualifier("imHotspotCache") Cache<String, Object> hotspotCache) {
        this.hotspotMapper = hotspotMapper;
        this.multiLevelCacheService = multiLevelCacheService;
        this.redisTemplate = redisTemplate;
        this.hotspotCache = hotspotCache;
        this.objectMapper = new ObjectMapper();
    }

    public String get(String cacheType, String cacheKey) {
        String fullKey = buildFullKey(cacheType, cacheKey);

        Object l1Value = hotspotCache.getIfPresent(fullKey);
        if (l1Value != null) {
            log.debug("[IM-Hotspot] L1命中: key={}", fullKey);
            incrementAccessCount(fullKey);
            return (String) l1Value;
        }

        Object l2Value = redisTemplate.opsForValue().get(fullKey);
        if (l2Value != null) {
            log.debug("[IM-Hotspot] L2命中: key={}", fullKey);
            hotspotCache.put(fullKey, l2Value);
            incrementAccessCount(fullKey);
            refreshRedisTTL(fullKey);
            return (String) l2Value;
        }

        ImHotspotCachePO po = loadFromDatabase(cacheType, cacheKey);
        if (po != null) {
            put(cacheType, cacheKey, po.getCacheValue());
            incrementAccessCount(fullKey);
            return po.getCacheValue();
        }

        log.debug("[IM-Hotspot] 未命中: key={}", fullKey);
        return null;
    }

    public void put(String cacheType, String cacheKey, String cacheValue) {
        String fullKey = buildFullKey(cacheType, cacheKey);

        hotspotCache.put(fullKey, cacheValue);

        try {
            redisTemplate.opsForValue().set(fullKey, cacheValue,
                    HOTSPOT_EXPIRE_MINUTES, TimeUnit.MINUTES);
        } catch (RedisConnectionFailureException e) {
            log.warn("[IM-Hotspot] Redis写入失败(连接失败): key={}, error={}", fullKey, e.getMessage());
        }

        log.debug("[IM-Hotspot] 写入缓存: key={}", fullKey);
    }

    public void evict(String cacheType, String cacheKey) {
        String fullKey = buildFullKey(cacheType, cacheKey);

        hotspotCache.invalidate(fullKey);

        try {
            redisTemplate.delete(fullKey);
        } catch (RedisConnectionFailureException e) {
            log.warn("[IM-Hotspot] Redis删除失败(连接失败): key={}, error={}", fullKey, e.getMessage());
        }

        hotspotMapper.delete(fullKey);

        log.debug("[IM-Hotspot] 删除缓存: key={}", fullKey);
    }

    private void incrementAccessCount(String fullKey) {
        AccessCounter counter = accessCounters.computeIfAbsent(fullKey, k -> new AccessCounter());
        counter.increment();

        if (counter.getCount() >= HOTSPOT_HIT_THRESHOLD) {
            markAsHotspot(fullKey);
            counter.reset();
        }
    }

    private void markAsHotspot(String fullKey) {
        try {
            int count = hotspotMapper.incrementHitCount(fullKey);
            if (count > 0) {
                log.info("[IM-Hotspot] 标记为热点: key={}", fullKey);
            }
        } catch (org.springframework.dao.DataAccessException e) {
            log.warn("[IM-Hotspot] 标记热点失败(数据库访问): key={}, error={}", fullKey, e.getMessage());
        }
    }

    private void refreshRedisTTL(String fullKey) {
        try {
            hotspotMapper.refreshHotspotTTL(fullKey);
        } catch (org.springframework.dao.DataAccessException e) {
            log.warn("[IM-Hotspot] 重置TTL失败(数据库访问): key={}, error={}", fullKey, e.getMessage());
        }
    }

    private ImHotspotCachePO loadFromDatabase(String cacheType, String cacheKey) {
        String fullKey = buildFullKey(cacheType, cacheKey);
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ImHotspotCachePO>();
        wrapper.eq("cache_key", fullKey)
               .eq("cache_type", cacheType)
               .eq("del_flag", 0);
        return hotspotMapper.selectOne(wrapper);
    }

    public void saveToDatabase(String cacheType, String cacheKey, String cacheValue) {
        String fullKey = buildFullKey(cacheType, cacheKey);

        ImHotspotCachePO po = new ImHotspotCachePO();
        po.setHotspotId(UUID.randomUUID().toString());
        po.setCacheKey(fullKey);
        po.setCacheValue(cacheValue);
        po.setCacheType(cacheType);
        po.setHitCount(0L);
        po.setLastAccessTime(LocalDateTime.now());
        po.setExpireTime(LocalDateTime.now().plusMinutes(HOTSPOT_EXPIRE_MINUTES));

        hotspotMapper.insert(po);
        log.debug("[IM-Hotspot] 保存到数据库: key={}", fullKey);
    }

    public List<HotspotCacheDTO> getHotspots(String cacheType, int limit) {
        List<ImHotspotCachePO> hotspots = hotspotMapper.selectHotspotsByType(cacheType, limit);
        return hotspots.stream()
                .map(this::convertToDTO)
                .toList();
    }

    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();

        var caffeineStats = hotspotCache.stats();
        stats.put("caffeine", Map.of(
                "size", hotspotCache.estimatedSize(),
                "hitCount", caffeineStats.hitCount(),
                "hitRate", String.format("%.2f%%", caffeineStats.hitRate() * 100),
                "evictionCount", caffeineStats.evictionCount()
        ));

        stats.put("accessCounters", accessCounters.size());

        return stats;
    }

    @Scheduled(fixedRate = 300000)
    public void cleanupExpiredHotspots() {
        log.info("[IM-Hotspot] 开始清理过期热点...");

        try {
            List<ImHotspotCachePO> expiringSoon = hotspotMapper.selectExpiringSoon(5);

            for (ImHotspotCachePO po : expiringSoon) {
                AccessCounter counter = accessCounters.get(po.getCacheKey());
                if (counter == null || counter.getCount() < HOTSPOT_HIT_THRESHOLD) {
                    evict(po.getCacheType(), po.getCacheKey());
                } else {
                    hotspotMapper.refreshHotspotTTL(po.getCacheKey());
                }
            }

            log.info("[IM-Hotspot] 清理完成，清理数量: {}", expiringSoon.size());

        } catch (org.springframework.dao.DataAccessException e) {
            log.error("[IM-Hotspot] 清理过期热点失败(数据库访问): error={}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("[IM-Hotspot] 清理过期热点失败: error={}", e.getMessage(), e);
        }
    }

    @Scheduled(fixedRate = 60000)
    public void persistAccessCounts() {
        try {
            for (Map.Entry<String, AccessCounter> entry : accessCounters.entrySet()) {
                if (entry.getValue().getCount() > 0) {
                    hotspotMapper.incrementHitCount(entry.getKey());
                }
            }
        } catch (org.springframework.dao.DataAccessException e) {
            log.warn("[IM-Hotspot] 持久化访问计数失败(数据库访问): error={}", e.getMessage());
        }
    }

    private String buildFullKey(String cacheType, String cacheKey) {
        return "im:hotspot:" + cacheType + ":" + cacheKey;
    }

    private HotspotCacheDTO convertToDTO(ImHotspotCachePO po) {
        return new HotspotCacheDTO(
                po.getHotspotId(),
                po.getCacheKey(),
                po.getCacheValue(),
                po.getCacheType(),
                (long) po.getHitCount(),
                po.getLastAccessTime() != null ?
                        po.getLastAccessTime().atZone(java.time.ZoneOffset.ofHours(8)).toInstant().toEpochMilli() : null,
                po.getExpireTime() != null ?
                        po.getExpireTime().atZone(java.time.ZoneOffset.ofHours(8)).toInstant().toEpochMilli() : null
        );
    }

    private static class AccessCounter {
        private final AtomicInteger count = new AtomicInteger(0);
        private volatile long lastResetTime = System.currentTimeMillis();

        public void increment() {
            long now = System.currentTimeMillis();
            if (now - lastResetTime > HOTSPOT_ACCESS_WINDOW * 1000) {
                count.set(0);
                lastResetTime = now;
            }
            count.incrementAndGet();
        }

        public int getCount() {
            return count.get();
        }

        public void reset() {
            count.set(0);
            lastResetTime = System.currentTimeMillis();
        }
    }
}
