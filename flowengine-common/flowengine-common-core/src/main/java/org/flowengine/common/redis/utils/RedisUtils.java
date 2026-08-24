package org.flowengine.common.redis.utils;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.flowengine.common.core.utils.SpringUtils;
import org.redisson.api.*;
import org.redisson.api.options.KeysScanOptions;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * redis 工具类
 *
 * @author 陈伟华
 * @version 3.1.0 新增
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@SuppressWarnings(value = {"unchecked", "rawtypes"})
public class RedisUtils {

    private static final RedissonClient CLIENT = SpringUtils.getBean(RedissonClient.class);

    public static long rateLimiter(String key, RateType rateType, int rate, int rateInterval) {
        return rateLimiter(key, rateType, rate, rateInterval, 0);
    }

    public static long rateLimiter(String key, RateType rateType, int rate, int rateInterval, int timeout) {
        RRateLimiter rateLimiter = CLIENT.getRateLimiter(key);
        rateLimiter.trySetRate(rateType, rate, Duration.ofSeconds(rateInterval), Duration.ofSeconds(timeout));
        if (rateLimiter.tryAcquire()) {
            return rateLimiter.availablePermits();
        } else {
            return -1L;
        }
    }

    public static RedissonClient getClient() {
        return CLIENT;
    }

    public static <T> void publish(String channelKey, T msg, Consumer<T> consumer) {
        RTopic topic = CLIENT.getTopic(channelKey);
        topic.publish(msg);
        consumer.accept(msg);
    }

    public static <T> void publish(String channelKey, T msg) {
        RTopic topic = CLIENT.getTopic(channelKey);
        topic.publish(msg);
    }

    public static <T> void subscribe(String channelKey, Class<T> clazz, Consumer<T> consumer) {
        RTopic topic = CLIENT.getTopic(channelKey);
        topic.addListener(clazz, (channel, msg) -> consumer.accept(msg));
    }

    public static <T> void setCacheObject(final String key, final T value) { setCacheObject(key, value, false); }
    public static <T> void setCacheObject(final String key, final T value, final boolean isSaveTtl) {
        RBucket<T> bucket = CLIENT.getBucket(key);
        if (isSaveTtl) {
            try { bucket.setAndKeepTTL(value); } catch (Exception e) {
                long timeToLive = bucket.remainTimeToLive();
                bucket.set(value, timeToLive == -1 ? null : Duration.ofMillis(timeToLive));
            }
        } else { bucket.set(value); }
    }
    public static <T> void setCacheObject(final String key, final T value, final Duration duration) { CLIENT.getBucket(key).set(value, duration); }
    public static <T> boolean setObjectIfAbsent(final String key, final T value, final Duration duration) { return CLIENT.getBucket(key).setIfAbsent(value, duration); }
    public static <T> boolean setObjectIfExists(final String key, final T value, final Duration duration) { return CLIENT.getBucket(key).setIfExists(value, duration); }
    public static <T> void addObjectListener(final String key, final ObjectListener listener) { CLIENT.getBucket(key).addListener(listener); }
    public static boolean expire(final String key, final long timeout) { return expire(key, Duration.ofSeconds(timeout)); }
    public static boolean expire(final String key, final Duration duration) { return CLIENT.getBucket(key).expire(duration); }
    public static <T> T getCacheObject(final String key) { return (T) CLIENT.getBucket(key).get(); }
    public static <T> long getTimeToLive(final String key) { return CLIENT.getBucket(key).remainTimeToLive(); }
    public static boolean deleteObject(final String key) { return CLIENT.getBucket(key).delete(); }
    public static void deleteObject(final Collection collection) { RBatch batch = CLIENT.createBatch(); collection.forEach(t -> batch.getBucket(t.toString()).deleteAsync()); batch.execute(); }
    public static boolean isExistsObject(final String key) { return CLIENT.getBucket(key).isExists(); }
    public static <T> boolean setCacheList(final String key, final List<T> dataList) { return CLIENT.getList(key).addAll(dataList); }
    public static <T> boolean addCacheList(final String key, final T data) { return CLIENT.getList(key).add(data); }
    public static <T> void addListListener(final String key, final ObjectListener listener) { CLIENT.getList(key).addListener(listener); }
    public static <T> List<T> getCacheList(final String key) { return (List<T>) (List<?>) CLIENT.getList(key).readAll(); }
    public static <T> List<T> getCacheListRange(final String key, int form, int to) { return (List<T>) (List<?>) CLIENT.getList(key).range(form, to); }
    public static <T> boolean setCacheSet(final String key, final Set<T> dataSet) { return CLIENT.getSet(key).addAll(dataSet); }
    public static <T> boolean addCacheSet(final String key, final T data) { return CLIENT.getSet(key).add(data); }
    public static <T> void addSetListener(final String key, final ObjectListener listener) { CLIENT.getSet(key).addListener(listener); }
    public static <T> Set<T> getCacheSet(final String key) { return (Set<T>) (Set<?>) CLIENT.getSet(key).readAll(); }
    public static <T> void setCacheMap(final String key, final Map<String, T> dataMap) { if (dataMap != null) CLIENT.getMap(key).putAll(dataMap); }
    public static <T> void addMapListener(final String key, final ObjectListener listener) { CLIENT.getMap(key).addListener(listener); }
    public static <T> Map<String, T> getCacheMap(final String key) { RMap<String, T> rMap = CLIENT.getMap(key); return (Map<String, T>) (Map<?, ?>) rMap.getAll(rMap.keySet()); }
    public static <T> Set<String> getCacheMapKeySet(final String key) { return (Set<String>) (Set<?>) CLIENT.getMap(key).keySet(); }
    public static <T> void setCacheMapValue(final String key, final String hKey, final T value) { CLIENT.getMap(key).put(hKey, value); }
    public static <T> T getCacheMapValue(final String key, final String hKey) { return (T) CLIENT.getMap(key).get(hKey); }
    public static <T> T delCacheMapValue(final String key, final String hKey) { return (T) CLIENT.getMap(key).remove(hKey); }
    public static <T> void delMultiCacheMapValue(final String key, final Set<String> hKeys) { RBatch batch = CLIENT.createBatch(); RMapAsync<String, T> rMap = batch.getMap(key); for (String hKey : hKeys) { rMap.removeAsync(hKey); } batch.execute(); }
    public static <K, V> Map<K, V> getMultiCacheMapValue(final String key, final Set<K> hKeys) { return (Map<K, V>) (Map<?, ?>) CLIENT.getMap(key).getAll((Set<Object>) (Set<?>) hKeys); }
    public static void setAtomicValue(String key, long value) { CLIENT.getAtomicLong(key).set(value); }
    public static long getAtomicValue(String key) { return CLIENT.getAtomicLong(key).get(); }
    public static long incrAtomicValue(String key) { return CLIENT.getAtomicLong(key).incrementAndGet(); }
    public static long decrAtomicValue(String key) { return CLIENT.getAtomicLong(key).decrementAndGet(); }
    public static Collection<String> keys(final String pattern) { return keys(KeysScanOptions.defaults().pattern(pattern).chunkSize(1000)); }
    public static Collection<String> keys(final KeysScanOptions keysScanOptions) { Stream<String> keysStream = CLIENT.getKeys().getKeysStream(keysScanOptions); return keysStream.collect(Collectors.toList()); }
    public static void deleteKeys(final String pattern) { CLIENT.getKeys().deleteByPattern(pattern); }
    public static Boolean hasKey(String key) { return CLIENT.getKeys().countExists(key) > 0; }
}
