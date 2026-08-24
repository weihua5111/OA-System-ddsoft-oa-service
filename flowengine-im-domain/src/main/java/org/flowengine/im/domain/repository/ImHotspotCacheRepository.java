package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImHotspotCache;

import java.util.List;
import java.util.Optional;

/**
 * ImHotspotCache Repository
 *
 * @author 陈伟华
 */
public interface ImHotspotCacheRepository {

    /**
     * Find hotspot cache by id.
     *
     * @param id the cache id
     * @return optional containing the cache
     */
    Optional<ImHotspotCache> findById(String id);

    /**
     * Find hotspot cache by cache key.
     *
     * @param cacheKey the cache key
     * @return optional containing the cache
     */
    Optional<ImHotspotCache> findByCacheKey(String cacheKey);

    /**
     * Delete hotspot cache by id.
     *
     * @param id the cache id
     */
    void deleteById(String id);

    /**
     * Delete hotspot cache by cache key.
     *
     * @param cacheKey the cache key
     */
    void deleteByCacheKey(String cacheKey);

    /**
     * Save a new hotspot cache.
     *
     * @param cache the cache to save
     * @return the saved cache
     */
    ImHotspotCache save(ImHotspotCache cache);

    /**
     * Update an existing hotspot cache.
     *
     * @param cache the cache to update
     * @return the updated cache
     */
    ImHotspotCache update(ImHotspotCache cache);

    /**
     * Find all hotspot caches by cache type.
     *
     * @param cacheType the cache type
     * @return list of caches
     */
    List<ImHotspotCache> findByCacheType(String cacheType);

    /**
     * Find all caches expiring soon.
     *
     * @return list of expiring caches
     */
    List<ImHotspotCache> findExpiringSoon();
}
