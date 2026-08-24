package org.flowengine.im.application.dto.monitor;

/**
 * Cache Statistics DTO
 * Tracks Caffeine and Redis cache metrics
 *
 * @author 陈伟华
 * @since 2026-05-10
 */
public record CacheStatsDTO(
    String cacheName,
    String cacheType,
    long hitCount,
    long missCount,
    double hitRate,
    long evictionCount,
    long size,
    long maxSize,
    long expirationCount,
    long loadSuccessCount,
    long loadFailureCount,
    double avgLoadTimeMs,
    long timestamp
) {}
