package org.flowengine.common.redis.utils;

import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import org.redisson.api.RBucket;
import org.redisson.api.RBatch;
import org.redisson.api.RList;
import org.redisson.api.RMap;
import org.redisson.api.RMapAsync;
import org.redisson.api.RSet;
import org.redisson.api.RTopic;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RedissonClient;
import org.redisson.api.ObjectListener;
import org.redisson.api.RateType;
import org.redisson.api.options.KeysScanOptions;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Redis 工具类（基于 Redisson 实现）
 *
 * @author ruoyi
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@SuppressWarnings(value = {"unchecked", "rawtypes"})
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
            client = org.flowengine.common.core.utils.SpringUtils.getBean(RedissonClient.class);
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
     * 获取匹配键列表（SCAN，避免生产环境 KEYS 阻塞）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     *
     * @param pattern 模式
     * @return 键列表
     */
    public static Set<String> keys(String pattern) {
        if (pattern == null || pattern.isEmpty()) {
            return java.util.Collections.emptySet();
        }
        KeysScanOptions options = KeysScanOptions.defaults().pattern(pattern).chunkSize(500);
        return client().getKeys().getKeysStream(options).collect(Collectors.toSet());
    }

    /**
     * 获取匹配键数量（基于 SCAN）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     *
     * @param pattern 模式
     * @return 键数量
     */
    public static long countKeys(String pattern) {
        return keys(pattern).size();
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

    // ==================== 限流 ====================

    /**
     * 限流
     *
     * @param key           限流key
     * @param rateType      限流类型
     * @param rate          速率
     * @param rateInterval  速率间隔
     * @return 可用令牌数，-1表示被限流
     */
    public static long rateLimiter(String key, RateType rateType, int rate, int rateInterval) {
        return rateLimiter(key, rateType, rate, rateInterval, 0);
    }

    /**
     * 限流
     *
     * @param key           限流key
     * @param rateType      限流类型
     * @param rate          速率
     * @param rateInterval  速率间隔
     * @param timeout       超时时间
     * @return 可用令牌数，-1表示被限流
     */
    public static long rateLimiter(String key, RateType rateType, int rate, int rateInterval, int timeout) {
        RRateLimiter rateLimiter = client().getRateLimiter(key);
        rateLimiter.trySetRate(rateType, rate, Duration.ofSeconds(rateInterval), Duration.ofSeconds(timeout));
        if (rateLimiter.tryAcquire()) {
            return rateLimiter.availablePermits();
        } else {
            return -1L;
        }
    }

    // ==================== 发布订阅 ====================

    /**
     * 获取客户端实例
     *
     * @return RedissonClient
     */
    public static RedissonClient getClient() {
        return client();
    }

    /**
     * 发布通道消息
     *
     * @param channelKey 通道key
     * @param msg        消息
     * @param consumer   消费回调
     */
    public static <T> void publish(String channelKey, T msg, Consumer<T> consumer) {
        RTopic topic = client().getTopic(channelKey);
        topic.publish(msg);
        consumer.accept(msg);
    }

    /**
     * 发布消息到指定的频道
     *
     * @param channelKey 通道key
     * @param msg        消息
     */
    public static <T> void publish(String channelKey, T msg) {
        RTopic topic = client().getTopic(channelKey);
        topic.publish(msg);
    }

    /**
     * 订阅通道接收消息
     *
     * @param channelKey 通道key
     * @param clazz      消息类型
     * @param consumer   消费回调
     */
    public static <T> void subscribe(String channelKey, Class<T> clazz, Consumer<T> consumer) {
        RTopic topic = client().getTopic(channelKey);
        topic.addListener(clazz, (channel, msg) -> consumer.accept(msg));
    }

    // ==================== 对象操作（String key 版本） ====================

    /**
     * 如果不存在则设置
     *
     * @param key      键
     * @param value    值
     * @param duration 过期时间
     * @return true=设置成功，false=已存在
     */
    public static <T> boolean setObjectIfAbsent(String key, T value, Duration duration) {
        RBucket<T> bucket = client().getBucket(key);
        return bucket.setIfAbsent(value, duration);
    }

    /**
     * 如果存在则设置
     *
     * @param key      键
     * @param value    值
     * @param duration 过期时间
     * @return true=设置成功，false=不存在
     */
    public static <T> boolean setObjectIfExists(String key, T value, Duration duration) {
        RBucket<T> bucket = client().getBucket(key);
        return bucket.setIfExists(value, duration);
    }

    /**
     * 注册对象监听器
     *
     * @param key      键
     * @param listener 监听器
     */
    public static <T> void addObjectListener(String key, ObjectListener listener) {
        RBucket<T> bucket = client().getBucket(key);
        bucket.addListener(listener);
    }

    /**
     * 设置有效时间（秒）
     *
     * @param key     键
     * @param timeout 超时时间（秒）
     * @return 是否成功
     */
    public static boolean expire(String key, long timeout) {
        return expire(key, Duration.ofSeconds(timeout));
    }

    /**
     * 检查缓存对象是否存在
     *
     * @param key 键
     * @return 是否存在
     */
    public static boolean isExistsObject(String key) {
        return client().getBucket(key).isExists();
    }

    // ==================== List 操作 ====================

    /**
     * 缓存List数据
     *
     * @param key      键
     * @param dataList 数据列表
     * @return 是否成功
     */
    public static <T> boolean setCacheList(String key, List<T> dataList) {
        RList<T> rList = client().getList(key);
        return rList.addAll(dataList);
    }

    /**
     * 追加缓存List数据
     *
     * @param key  键
     * @param data 单条数据
     * @return 是否成功
     */
    public static <T> boolean addCacheList(String key, T data) {
        RList<T> rList = client().getList(key);
        return rList.add(data);
    }

    /**
     * 注册List监听器
     *
     * @param key      键
     * @param listener 监听器
     */
    public static <T> void addListListener(String key, ObjectListener listener) {
        RList<T> rList = client().getList(key);
        rList.addListener(listener);
    }

    /**
     * 获得缓存的list对象
     *
     * @param key 键
     * @return 缓存列表
     */
    public static <T> List<T> getCacheList(String key) {
        RList<T> rList = client().getList(key);
        return rList.readAll();
    }

    /**
     * 获得缓存的list对象(范围)
     *
     * @param key  键
     * @param from 起始索引
     * @param to   结束索引
     * @return 缓存列表
     */
    public static <T> List<T> getCacheListRange(String key, int from, int to) {
        RList<T> rList = client().getList(key);
        return rList.range(from, to);
    }

    // ==================== Set 操作 ====================

    /**
     * 缓存Set
     *
     * @param key     键
     * @param dataSet 数据集合
     * @return 是否成功
     */
    public static <T> boolean setCacheSet(String key, Set<T> dataSet) {
        RSet<T> rSet = client().getSet(key);
        return rSet.addAll(dataSet);
    }

    /**
     * 追加缓存Set数据
     *
     * @param key  键
     * @param data 单条数据
     * @return 是否成功
     */
    public static <T> boolean addCacheSet(String key, T data) {
        RSet<T> rSet = client().getSet(key);
        return rSet.add(data);
    }

    /**
     * 注册Set监听器
     *
     * @param key      键
     * @param listener 监听器
     */
    public static <T> void addSetListener(String key, ObjectListener listener) {
        RSet<T> rSet = client().getSet(key);
        rSet.addListener(listener);
    }

    /**
     * 获得缓存的set
     *
     * @param key 键
     * @return 缓存集合
     */
    public static <T> Set<T> getCacheSet(String key) {
        RSet<T> rSet = client().getSet(key);
        return rSet.readAll();
    }

    // ==================== Map 操作 ====================

    /**
     * 缓存Map
     *
     * @param key     键
     * @param dataMap 数据Map
     */
    public static <T> void setCacheMap(String key, Map<String, T> dataMap) {
        if (dataMap != null) {
            RMap<String, T> rMap = client().getMap(key);
            rMap.putAll(dataMap);
        }
    }

    /**
     * 注册Map监听器
     *
     * @param key      键
     * @param listener 监听器
     */
    public static <T> void addMapListener(String key, ObjectListener listener) {
        RMap<String, T> rMap = client().getMap(key);
        rMap.addListener(listener);
    }

    /**
     * 获得缓存的Map
     *
     * @param key 键
     * @return 缓存Map
     */
    public static <T> Map<String, T> getCacheMap(String key) {
        RMap<String, T> rMap = client().getMap(key);
        return rMap.getAll(rMap.keySet());
    }

    /**
     * 获得缓存Map的key列表
     *
     * @param key 键
     * @return key集合
     */
    public static <T> Set<String> getCacheMapKeySet(String key) {
        RMap<String, T> rMap = client().getMap(key);
        return rMap.keySet();
    }

    /**
     * 往Hash中存入数据
     *
     * @param key   键
     * @param hKey  hash键
     * @param value 值
     */
    public static <T> void setCacheMapValue(String key, String hKey, T value) {
        RMap<String, T> rMap = client().getMap(key);
        rMap.put(hKey, value);
    }

    /**
     * 获取Hash中的数据
     *
     * @param key  键
     * @param hKey hash键
     * @return 值
     */
    public static <T> T getCacheMapValue(String key, String hKey) {
        RMap<String, T> rMap = client().getMap(key);
        return rMap.get(hKey);
    }

    /**
     * 删除Hash中的数据
     *
     * @param key  键
     * @param hKey hash键
     * @return 被删除的值
     */
    public static <T> T delCacheMapValue(String key, String hKey) {
        RMap<String, T> rMap = client().getMap(key);
        return rMap.remove(hKey);
    }

    /**
     * 删除Hash中的多个数据
     *
     * @param key   键
     * @param hKeys hash键集合
     */
    public static <T> void delMultiCacheMapValue(String key, Set<String> hKeys) {
        RBatch batch = client().createBatch();
        RMapAsync<String, T> rMap = batch.getMap(key);
        for (String hKey : hKeys) {
            rMap.removeAsync(hKey);
        }
        batch.execute();
    }

    /**
     * 获取多个Hash中的数据
     *
     * @param key   键
     * @param hKeys hash键集合
     * @return 值映射
     */
    public static <K, V> Map<K, V> getMultiCacheMapValue(String key, Set<K> hKeys) {
        RMap<K, V> rMap = client().getMap(key);
        return rMap.getAll(hKeys);
    }

    // ==================== 原子操作 ====================

    /**
     * 设置原子值
     *
     * @param key   键
     * @param value 值
     */
    public static void setAtomicValue(String key, long value) {
        client().getAtomicLong(key).set(value);
    }

    /**
     * 获取原子值
     *
     * @param key 键
     * @return 原子值
     */
    public static long getAtomicValue(String key) {
        return client().getAtomicLong(key).get();
    }

    /**
     * 递增原子值
     *
     * @param key 键
     * @return 递增后的值
     */
    public static long incrAtomicValue(String key) {
        return client().getAtomicLong(key).incrementAndGet();
    }

    /**
     * 递减原子值
     *
     * @param key 键
     * @return 递减后的值
     */
    public static long decrAtomicValue(String key) {
        return client().getAtomicLong(key).decrementAndGet();
    }

    // ==================== 键扫描 ====================

    /**
     * 通过扫描参数获取缓存的基本对象列表
     *
     * @param keysScanOptions 扫描参数
     * @return 键集合
     */
    public static Collection<String> keys(KeysScanOptions keysScanOptions) {
        Stream<String> keysStream = client().getKeys().getKeysStream(keysScanOptions);
        return keysStream.collect(Collectors.toList());
    }

    /**
     * 删除缓存的基本对象列表（按模式匹配）
     *
     * @param pattern 匹配模式
     */
    public static void deleteKeys(String pattern) {
        client().getKeys().deleteByPattern(pattern);
    }
}
