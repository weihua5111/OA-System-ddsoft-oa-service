package org.flowengine.oaproject.task.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * OA任务模块缓存服务 - 领域层别名
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OaTaskCacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    @Qualifier("taskListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> taskListCache;
    @Qualifier("taskDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> taskDetailCache;
    @Qualifier("taskStatCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> taskStatCache;

    private static final long L1_TTL_TASK_LIST = 30;
    private static final long L1_TTL_TASK_DETAIL = 60;
    private static final long L1_TTL_TASK_STAT = 30;
    private static final long L2_TTL_LIST = 5;
    private static final long L2_TTL_DETAIL = 10;
    private static final long L2_TTL_STAT = 2;

    @SuppressWarnings("unchecked")
    public <T> T getFromL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key) {
        Object value = cache.getIfPresent(key);
        if (value != null) {
            log.debug("OaTask L1 hit: {}", key);
            return (T) value;
        }
        return null;
    }

    public void setToL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key, Object value, long ttlSeconds) {
        cache.put(key, value);
        log.debug("OaTask L1 set: {}, ttl: {}s", key, ttlSeconds);
    }

    public void evictL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key) {
        cache.invalidate(key);
        log.debug("OaTask L1 evict: {}", key);
    }

    @SuppressWarnings("unchecked")
    public <T> T getFromL2(String key) {
        Object value = redisTemplate.opsForValue().get(key);
        if (value != null) {
            log.debug("OaTask L2 hit: {}", key);
        }
        return (T) value;
    }

    public void setToL2(String key, Object value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
        log.debug("OaTask L2 set: {}, ttl: {} {}", key, timeout, unit);
    }

    public void evictL2(String key) {
        redisTemplate.delete(key);
        log.debug("OaTask L2 evict: {}", key);
    }

    public void evictL2ByPattern(String pattern) {
        var keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.debug("OaTask L2 evict by pattern: {}", pattern);
        }
    }

    public String taskListKey(String suffix) {
        return OaTaskConstants.CACHE_TASK_LIST + suffix;
    }

    public String taskDetailKey(Long id) {
        return OaTaskConstants.CACHE_TASK_DETAIL + id;
    }

    public String taskStatKey(String suffix) {
        return OaTaskConstants.CACHE_TASK_STAT + suffix;
    }

    public Object getTaskListFromL1(String key) {
        return getFromL1(taskListCache, key);
    }

    public void setTaskListToL1(String key, Object value) {
        setToL1(taskListCache, key, value, L1_TTL_TASK_LIST);
    }

    public void evictTaskListCache() {
        taskListCache.invalidateAll();
        evictL2ByPattern(OaTaskConstants.CACHE_TASK_LIST + "*");
    }

    public Object getTaskDetailFromL1(String key) {
        return getFromL1(taskDetailCache, key);
    }

    public void setTaskDetailToL1(String key, Object value) {
        setToL1(taskDetailCache, key, value, L1_TTL_TASK_DETAIL);
    }

    public void evictTaskDetailCache(Long id) {
        evictL1(taskDetailCache, taskDetailKey(id));
        evictL2(taskDetailKey(id));
    }

    public Object getTaskStatFromL1(String key) {
        return getFromL1(taskStatCache, key);
    }

    public void setTaskStatToL1(String key, Object value) {
        setToL1(taskStatCache, key, value, L1_TTL_TASK_STAT);
    }

    public void evictTaskStatCache() {
        taskStatCache.invalidateAll();
        evictL2ByPattern(OaTaskConstants.CACHE_TASK_STAT + "*");
    }
}
