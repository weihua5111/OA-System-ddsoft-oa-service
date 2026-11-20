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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
 *
 * <p>20261115-chenweihua 失效事务感知（审计 M2）：写服务在事务内调失效，若立即删缓存，
 * 并发读会在事务提交前回填旧值，首页最长陈旧一个 TTL。故 evict/evictPattern 在事务活跃时
 * 注册 afterCommit 回调延迟执行（回滚则不失效，缓存与库一致）；B4 各写服务与采集服务统一经此修复。</p>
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

    /** 精确失效。20261115-chenweihua 事务内延迟到提交后执行（审计 M2，见类注释）；失败只告警，TTL 兜底 */
    public void evict(String... keys) {
        List<String> keyList = List.of(keys);
        afterCommitOrNow(() -> {
            try {
                stringRedisTemplate.delete(keyList);
            } catch (Exception e) {
                log.warn("[指标缓存] 失效失败跳过 keys={}：{}", keyList, e.getMessage());
            }
        });
    }

    /** 模式失效（SCAN 渐进遍历，不用 KEYS 阻塞）；事务内延迟到提交后；失败只告警，TTL 兜底 */
    public void evictPattern(String pattern) {
        afterCommitOrNow(() -> {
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
        });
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

    /**
     * 20261115-chenweihua 缓存依赖探针（任务书 §7.5：health 须覆盖缓存）。
     * 独立随机 key 写-读-删往返：并发探针互不覆盖；任一步异常或读回不符返回 false。
     * 为什么不走业务 evict 入口：探针要立即反映 Redis 现状，不能被事务延迟。
     */
    public boolean probe() {
        String key = "ind:health:probe:" + UUID.randomUUID();
        try {
            stringRedisTemplate.opsForValue().set(key, "1", TTL);
            String value = stringRedisTemplate.opsForValue().get(key);
            stringRedisTemplate.delete(key);
            return "1".equals(value);
        } catch (Exception e) {
            log.warn("[指标缓存] 探针失败：{}", e.getMessage());
            return false;
        }
    }

    /**
     * 20261115-chenweihua 事务感知执行：事务活跃时注册 afterCommit 回调（提交后才失效，
     * 回滚不触发——数据没变缓存也不该动）；无事务立即执行。
     * 所有失效入口统一经此，调用方（B4 写服务/采集服务）无需各自处理事务时序。
     */
    private void afterCommitOrNow(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}