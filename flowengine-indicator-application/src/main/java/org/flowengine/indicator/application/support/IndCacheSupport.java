package org.flowengine.indicator.application.support;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 20261115-chenweihua
 * 指标模块读侧 Redis 缓存（任务书 §7.1：序列/单位明细/聚合结果走缓存，写后主动失效）。
 *
 * <p>为什么用 StringRedisTemplate＋私有 ObjectMapper 而不是 RedisUtils/Redisson：
 * 框架 Redisson 用 Kryo5Codec（运行时类 ID 表），应用重启后旧缓存全部解码失败；
 * 且容器里有两个非 @Primary 的 RedissonClient bean，注入歧义。
 * JSON 按字段名编解码，重启/多实例/跨版本都稳定（与 RefreshTokenService 同一取舍）。</p>
 *
 * <p>私有 ObjectMapper 不复用全局 bean：全局配置把 Number 序列化成 String（前端契约），
 * 缓存内部往返不需要该口径，也避免全局配置变更悄悄改变缓存格式。
 * 缓存是旁路：读失败按 miss 回源、写失败只告警，Redis 不可用不得阻断业务。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IndCacheSupport {

    /** 聚合类缓存 TTL（任务书 §7.1 建议 5~10 分钟，取下限保证写后失效兜底时效） */
    private static final Duration TTL = Duration.ofMinutes(5);

    private static final String SERIES_PREFIX = "ind:series:";
    private static final String UNITS_PREFIX = "ind:units:";
    public static final String HOME_KEY = "ind:home:summary";
    public static final String QUALITY_KEY = "ind:quality:summary";
    public static final String ALERT_META_KEY = "ind:alert:meta";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static {
        MAPPER.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        MAPPER.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    private final StringRedisTemplate stringRedisTemplate;

    public static String seriesKey(String indicatorId) {
        return SERIES_PREFIX + indicatorId;
    }

    /** 单位明细 key：unitId 缺省按 HQ（与读侧缺省口径一致） */
    public static String unitsKey(String indicatorId, String unitId) {
        String unit = unitId == null || unitId.isBlank() ? "HQ" : unitId;
        return UNITS_PREFIX + indicatorId + ":" + unit;
    }

    /** 读缓存；miss 或 Redis/解码异常一律返回 null 回源 */
    public <T> T get(String key, Class<T> type) {
        try {
            String json = stringRedisTemplate.opsForValue().get(key);
            return json == null ? null : MAPPER.readValue(json, type);
        } catch (Exception e) {
            log.warn("[指标缓存] 读取失败按 miss 处理 key={}：{}", key, e.getMessage());
            return null;
        }
    }

    /** 读缓存（泛型集合用 TypeReference） */
    public <T> T get(String key, TypeReference<T> type) {
        try {
            String json = stringRedisTemplate.opsForValue().get(key);
            return json == null ? null : MAPPER.readValue(json, type);
        } catch (Exception e) {
            log.warn("[指标缓存] 读取失败按 miss 处理 key={}：{}", key, e.getMessage());
            return null;
        }
    }

    /** 写缓存；失败只告警不阻断 */
    public void put(String key, Object value) {
        try {
            stringRedisTemplate.opsForValue().set(key, MAPPER.writeValueAsString(value), TTL);
        } catch (Exception e) {
            log.warn("[指标缓存] 写入失败跳过 key={}：{}", key, e.getMessage());
        }
    }

    /** 精确失效 */
    public void evict(String... keys) {
        try {
            stringRedisTemplate.delete(List.of(keys));
        } catch (Exception e) {
            log.warn("[指标缓存] 失效失败跳过 keys={}：{}", List.of(keys), e.getMessage());
        }
    }

    /** 模式失效（SCAN 渐进遍历，不用 KEYS 阻塞）；失败只告警，TTL 兜底 */
    public void evictPattern(String pattern) {
        try {
            List<String> keys = new ArrayList<>();
            try (Cursor<String> cursor = stringRedisTemplate.scan(
                ScanOptions.scanOptions().match(pattern).count(200).build())) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }
            if (!keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("[指标缓存] 模式失效失败跳过 pattern={}：{}", pattern, e.getMessage());
        }
    }

    /** 指标域写后失效：该指标序列＋全部单位明细＋元监控＋首页 */
    public void evictIndicatorCaches(String indicatorId) {
        evict(seriesKey(indicatorId), ALERT_META_KEY, HOME_KEY);
        evictPattern(UNITS_PREFIX + indicatorId + ":*");
    }

    /** 治理域写后失效：元监控＋首页 */
    public void evictGovernanceCaches() {
        evict(ALERT_META_KEY, HOME_KEY);
    }

    /** 运营域写后失效：首页（待办/工单计数影响首页汇总） */
    public void evictHomeCache() {
        evict(HOME_KEY);
    }
}