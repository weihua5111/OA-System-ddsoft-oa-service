package org.flowengine.im.domain.repository;

import java.util.concurrent.Callable;

/**
 * IM 多级缓存端口（20261209 R6-2 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.cache.ImMultiLevelCacheService}
 * （L1 Caffeine + L2 Redis 实现，必须留在 infrastructure）。
 * 这里只抽应用层实际调用的两个方法。
 */
public interface ImMultiLevelCachePort {

    /**
     * 读缓存，未命中则用 {@code loader} 回源并写入两级缓存。
     *
     * @param cacheName  缓存名（L1 命名空间）
     * @param key        缓存 key
     * @param type       值类型
     * @param loader     回源加载器
     * @param ttlSeconds L2 过期秒数
     */
    <T> T get(String cacheName, String key, Class<T> type, Callable<T> loader, long ttlSeconds);

    /** 驱逐指定缓存名下的一个 key（两级同时清）。 */
    void evict(String cacheName, String key);
}
