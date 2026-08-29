package org.flowengine.common.redis.manager;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spring Cache 多级缓存管理器
 *
 * @author 陈伟华
 */
@Slf4j
public class PlusSpringCacheManager extends ConcurrentMapCacheManager {

    private final Map<String, Long> cacheTtlMap = new ConcurrentHashMap<>();
    private long defaultDuration = 3600;

    public PlusSpringCacheManager() {
        super();
    }

    public void setDefaultDuration(long defaultDuration) {
        this.defaultDuration = defaultDuration;
    }

    public void setCacheTtlMap(Map<String, Long> cacheTtlMap) {
        this.cacheTtlMap.putAll(cacheTtlMap);
    }

    @Override
    public Cache getCache(String name) {
        return super.getCache(name);
    }
}
