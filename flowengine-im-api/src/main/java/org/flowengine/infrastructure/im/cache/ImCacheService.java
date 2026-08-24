package org.flowengine.infrastructure.im.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

@Slf4j
@Service
public class ImCacheService {
    private final Map<String, Object> cache = new ConcurrentHashMap<>();

    public void set(String key, Object value) {
        cache.put(key, value);
    }

    public Object get(String key) {
        return cache.get(key);
    }

    public void delete(String key) {
        cache.remove(key);
    }
}
