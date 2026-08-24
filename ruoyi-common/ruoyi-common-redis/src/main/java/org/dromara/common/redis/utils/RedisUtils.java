package org.dromara.common.redis.utils;

import org.redisson.api.RBucket;
import org.redisson.api.RBatch;
import org.redisson.api.RedissonClient;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis 工具类（基于 Redisson 实现）
 *
 * @author ruoyi
 */
public class RedisUtils {

    /**
     * 默认过期时间
     */
    public static final long DEFAULT_EXPIRE = -1;

    /**
     * 缓存键前缀
     */
    public static final String SYS_CACHE_KEY = "sys_cache";

    /**
     * 限流键前缀
     */
    public static final String RATE_LIMIT_KEY = "rate_limit";

    /**
     * 表达式缓存键前缀
     */
    public static final String EXPR_CACHE_KEY = "expr_cache";

    /**
     * 锁定缓存键前缀
     */
    public static final String LOCK_KEY = "lock";

    /**
     * 队列缓存键前缀
     */
    public static final String QUEUE_KEY = "queue";

    private static RedissonClient client;

    private static RedissonClient client() {
        if (client == null) {
            client = org.dromara.common.core.utils.SpringUtils.getBean(RedissonClient.class);
        }
        return client;
    }

    /**
     * 获取过期时间
     *
     * @param key 键
     * @return 过期时间
     */
    public static Long getExpire(Object key) {
        return getExpire(key, TimeUnit.SECONDS);
    }

    /**
     * 获取过期时间
     *
     * @param key 键
     * @param timeUnit 时间单位
     * @return 过期时间
     */
    public static Long getExpire(Object key, TimeUnit timeUnit) {
        Long ttl = getTimeToLive(String.valueOf(key));
        if (ttl == null || ttl < 0) {
            return null;
        }
        return timeUnit == TimeUnit.SECONDS ? ttl / 1000 : ttl;
    }

    /**
     * 获取缓存TTL
     *
     * @param key 键
     * @param timeUnit 时间单位
     * @return TTL
     */
    public static Long getCacheTtl(Object key, TimeUnit timeUnit) {
        Long ttl = getTimeToLive(String.valueOf(key));
        if (ttl == null || ttl < 0) {
            return null;
        }
        return timeUnit == TimeUnit.SECONDS ? ttl / 1000 : ttl;
    }

    /**
     * 判断缓存是否存在
     *
     * @param key 键
     * @return 是否存在
     */
    public static boolean hasKey(Object key) {
        return client().getBucket(String.valueOf(key)).isExists();
    }

    /**
     * 删除缓存
     *
     * @param key 键
     */
    public static void deleteObject(Object key) {
        client().getBucket(String.valueOf(key)).delete();
    }

    /**
     * 批量删除缓存
     *
     * @param keys 键集合
     */
    public static void deleteObject(Collection<?> keys) {
        RBatch batch = client().createBatch();
        keys.forEach(t -> batch.getBucket(t.toString()).deleteAsync());
        batch.execute();
    }

    /**
     * 获取缓存对象
     *
     * @param key 键
     * @return 缓存对象
     */
    public static <T> T getCacheObject(Object key) {
        RBucket<T> bucket = client().getBucket(String.valueOf(key));
        return bucket.get();
    }

    /**
     * 获取缓存列表
     *
     * @param key 键
     * @return 缓存列表
     */
    public static <T> Collection<T> getCacheList(Object key) {
        return null;
    }

    /**
     * 获取缓存Map
     *
     * @param key 键
     * @return 缓存Map
     */
    public static <V> Map<String, V> getCacheMap(Object key) {
        return null;
    }

    /**
     * 获取缓存Set
     *
     * @param key 键
     * @return 缓存Set
     */
    public static <T> Set<T> getCacheSet(Object key) {
        return null;
    }

    /**
     * 设置缓存对象
     *
     * @param key 键
     * @param value 值
     */
    public static <T> void setCacheObject(Object key, T value) {
        client().getBucket(String.valueOf(key)).set(value);
    }

    /**
     * 设置缓存对象
     *
     * @param key 键
     * @param value 值
     * @param timeout 过期时间
     * @param timeUnit 时间单位
     */
    public static <T> void setCacheObject(Object key, T value, long timeout, TimeUnit timeUnit) {
        client().getBucket(String.valueOf(key)).set(value, Duration.of(timeout, timeUnit.toChronoUnit()));
    }

    /**
     * 设置缓存列表
     *
     * @param key 键
     * @param value 值
     */
    public static <T> void setCacheList(Object key, Collection<T> value) {
    }

    /**
     * 设置缓存Map
     *
     * @param key 键
     * @param value 值
     */
    public static <V> void setCacheMap(Object key, Map<String, V> value) {
    }

    /**
     * 设置缓存Set
     *
     * @param key 键
     * @param value 值
     */
    public static <T> void setCacheSet(Object key, Set<T> value) {
    }

    /**
     * 追加缓存Map项
     *
     * @param key 键
     * @param mapKey Map键
     * @param value 值
     */
    public static <V> void addCacheMapValue(Object key, String mapKey, V value) {
    }

    /**
     * 获取缓存Map项
     *
     * @param key 键
     * @param mapKey Map键
     * @return 值
     */
    public static <V> V getCacheMapValue(Object key, String mapKey) {
        return null;
    }

    /**
     * 删除缓存Map项
     *
     * @param key 键
     * @param mapKey Map键
     */
    public static void delCacheMapValue(Object key, String mapKey) {
    }

    /**
     * 设置过期时间
     *
     * @param key 键
     * @param timeout 过期时间
     * @param timeUnit 时间单位
     */
    public static boolean expire(Object key, long timeout, TimeUnit timeUnit) {
        return client().getBucket(String.valueOf(key)).expire(Duration.of(timeout, timeUnit.toChronoUnit()));
    }

    /**
     * 获取自增序列
     *
     * @param key 键
     * @return 自增值
     */
    public static long increment(Object key) {
        return increment(key, 1);
    }

    /**
     * 获取自增序列
     *
     * @param key 键
     * @param delta 增量
     * @return 自增值
     */
    public static long increment(Object key, long delta) {
        return client().getAtomicLong(String.valueOf(key)).addAndGet(delta);
    }

    /**
     * 获取自减值
     *
     * @param key 键
     * @param delta 减量
     * @return 自减值
     */
    public static long decrement(Object key, long delta) {
        return client().getAtomicLong(String.valueOf(key)).addAndGet(-delta);
    }

    /**
     * 获取队列长度
     *
     * @param key 键
     * @return 队列长度
     */
    public static long getQueueSize(String key) {
        return 0;
    }

    /**
     * 队列移出
     *
     * @param key 键
     * @return 移出的值
     */
    public static <T> T deQueue(String key) {
        return null;
    }

    /**
     * 队列移出
     *
     * @param key 键
     * @param timeout 超时时间
     * @param timeUnit 时间单位
     * @return 移出的值
     */
    public static <T> T deQueue(String key, long timeout, TimeUnit timeUnit) {
        return null;
    }

    /**
     * 队列移除
     *
     * @param key 键
     * @param value 值
     * @return 移除数量
     */
    public static long remove(String key, Object value) {
        return 0;
    }

    /**
     * 队列添加
     *
     * @param key 键
     * @param value 值
     */
    public static <T> void addQueue(String key, T value) {
    }

    /**
     * 获取匹配键列表
     *
     * @param pattern 模式
     * @return 键列表
     */
    public static Set<String> keys(String pattern) {
        return null;
    }

    /**
     * 获取匹配键数量
     *
     * @param pattern 模式
     * @return 键数量
     */
    public static long countKeys(String pattern) {
        return 0;
    }

    /**
     * 批量查询缓存
     *
     * @param keys 键列表
     * @return 缓存对象映射
     */
    public static <T, V> Map<T, V> getCacheObjects(Collection<T> keys) {
        return keys.stream()
            .collect(java.util.stream.Collectors.toMap(key -> key, RedisUtils::getCacheObject));
    }

    /**
     * 批量设置缓存
     *
     * @param cacheObjects 缓存对象映射
     */
    public static <T, V> void setCacheObjects(Map<T, V> cacheObjects) {
        cacheObjects.forEach(RedisUtils::setCacheObject);
    }

    /**
     * 复制键
     *
     * @param srcKey 源键
     * @param destKey 目标键
     * @param expire 过期时间
     * @param timeUnit 时间单位
     */
    public static void copy(String srcKey, String destKey, long expire, TimeUnit timeUnit) {
    }

    /**
     * 设置缓存对象（带 Duration）
     *
     * @param key 键
     * @param value 值
     * @param duration 过期时间
     */
    public static <T> void setCacheObject(Object key, T value, Duration duration) {
        client().getBucket(String.valueOf(key)).set(value, duration);
    }

    /**
     * 设置缓存对象（带 boolean 标记）
     *
     * @param key 键
     * @param value 值
     * @param isSaveTtl 是否保留 TTL
     */
    public static <T> void setCacheObject(Object key, T value, boolean isSaveTtl) {
        RBucket<T> bucket = client().getBucket(String.valueOf(key));
        if (isSaveTtl) {
            try {
                bucket.setAndKeepTTL(value);
            } catch (Exception e) {
                long timeToLive = bucket.remainTimeToLive();
                if (timeToLive == -1) {
                    bucket.set(value);
                } else {
                    bucket.set(value, Duration.ofMillis(timeToLive));
                }
            }
        } else {
            bucket.set(value);
        }
    }

    /**
     * 获取 TTL（毫秒）
     *
     * @param key 键
     * @return TTL
     */
    public static Long getTimeToLive(String key) {
        return client().getBucket(key).remainTimeToLive();
    }

    /**
     * 设置过期时间（Duration）
     *
     * @param key 键
     * @param duration 过期时间
     */
    public static boolean expire(String key, Duration duration) {
        return client().getBucket(key).expire(duration);
    }

    /**
     * 删除缓存（返回 boolean）
     *
     * @param key 键
     * @return 是否成功
     */
    public static boolean deleteObject(String key) {
        return client().getBucket(key).delete();
    }
}
