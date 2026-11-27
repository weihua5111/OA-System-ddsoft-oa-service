package org.flowengine.system.menu.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * MenuCompatController 的二级缓存（L1 Caffeine + L2 Redis）。
 *
 * <p>多实例部署下，Caffeine L1 是进程内缓存，各实例独立；
 * Redis L2 是分布式缓存，所有实例共享。读时 L1→L2→DB，写时两级同时失效。
 *
 * <p>缓存粒度：按菜单类型 typeId 缓存菜单列表 JSON 形态。
 * 菜单数据为租户/类型维度共享的元数据，没有用户维度，因此不需要按用户分缓存。
 *
 * <p>缓存 key：一律经 {@link #normalizeKey(String)} 归一后再使用（读、写、失效三条路径必须用
 * 同一个 key，否则失效打不中，见该方法的说明）。
 *
 * <p>失效策略：由 {@link MenuCompatController} 的写操作（saveMenu / delMenu / updateSort / delMenuType 等）
 * 调用 {@link #evictMenuList(Long)} / {@link #evictAllMenuLists()} 同时清理 L1 + L2。
 *
 * @author 陈伟华
 * @author AI-Assistant (20260811-重构为 L1+L2)
 */
@Slf4j
@Component
public class MenuCompatCache {

    // ==================== L1 Caffeine ====================

    /** L1 菜单列表缓存（key = {@link #normalizeKey(String)} 归一后的 menuTypeId，value = 该类型下的菜单 Map 列表） */
    private final Cache<String, List<Map<String, Object>>> menuListCache;

    /** L1 全菜单列表缓存（key 固定为 KEY_ALL，value = 全部菜单 Map 列表） */
    private final Cache<String, List<Map<String, Object>>> allMenusCache;

    // ==================== L2 Redis ====================

    private static final String KEY_PREFIX = "menu:compat:list:";
    private static final String KEY_ALL = "menu:compat:list:ALL";
    private static final Duration REDIS_TTL = Duration.ofMinutes(30);

    /**
     * 大数菜单套 ID 形态的判定式：16 位以上纯数字。
     *
     * <p>必须是 16 位以上：JS Number 是 IEEE-754 double，只有精度撑到 2^53 以上的大数 ID
     * （雪花 ID 19 位）才会在前端被截断，短 ID（如 21~33）不存在这个问题，原样做 key 即可。
     */
    private static final Pattern BIG_DECIMAL_ID = Pattern.compile("\\d{16,}");

    /**
     * 大数 ID 归一时保留的前缀长度，与 {@code MenuCompatController#getMenuByMenuType}
     * 里 SQL 精度丢失兜底用的前缀长度是同一个值，故由本类持有、Controller 引用，避免两处各写一遍而漂移。
     */
    public static final int BIG_ID_PREFIX_LEN = 14;

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    // ==================== 构造块：初始化 Caffeine L1 ====================

    public MenuCompatCache(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;

        // 最多 64 套菜单类型（实际系统远小于此）；TTL 10 分钟，写操作主动失效兜底
        this.menuListCache = Caffeine.newBuilder()
                .maximumSize(64)
                .expireAfterWrite(Duration.ofMinutes(10))
                .recordStats()
                .build();

        // 全菜单一般 200-500 条；TTL 10 分钟
        this.allMenusCache = Caffeine.newBuilder()
                .maximumSize(1)
                .expireAfterWrite(Duration.ofMinutes(10))
                .recordStats()
                .build();

        log.info("[MenuCompatCache] L1 Caffeine 初始化完成: menuList maxSize=64 ttl=10m, allMenus maxSize=1 ttl=10m");
    }

    // ==================== key 归一 ====================

    /**
     * 把前端传来的菜单套 ID 归一成稳定的缓存 key。
     *
     * <p>【20261015-chenweihua-修复陈旧缓存清不掉】归一化前，写入侧用请求里的原始 type 串，
     * 失效侧 {@link #evictMenuList(Long)} 用 {@code String.valueOf(typeId)}，两侧各自拼 key：
     * 前端大数精度丢失时（雪花 ID 被 JS Number 截成 2056661566607929300 这类形态），
     * 两个字符串不相等 → 这条缓存永远清不掉，只能等 L1 10 分钟 / L2 30 分钟 TTL 自己过期，
     * 期间持续返回变更前的菜单。库里已存在被截断的 type（sys_menu 中 2056661566607929300 与
     * 2056661566607929346 并存），说明该形态确实会打到本接口，不是理论风险。
     *
     * <p>归一规则与 getMenuByMenuType 的 SQL 匹配规则严格同源：16 位以上纯数字取前
     * {@link #BIG_ID_PREFIX_LEN} 位（SQL 对同一形态正是用 {@code LIKE 前14位%} 兜底），
     * 因此同一逻辑菜单套的所有拼写必然收敛到同一个 key，失效随之命中。
     * 取前缀可能把两套菜单并入同一 key，但那种情况下 SQL 的 OR 分支本来就会把两套一起查出来，
     * 缓存内容与 DB 结果一致，不引入新偏差；最坏只是多失效一次，属安全的过度失效。
     *
     * @param type 原始 type 串（请求参数或 typeId 的字符串形态）
     * @return 归一后的 key；入参为 null 时返回 null
     */
    static String normalizeKey(String type) {
        if (type == null) {
            return null;
        }
        String key = type.trim();
        return isBigDecimalId(key) ? key.substring(0, BIG_ID_PREFIX_LEN) : key;
    }

    /**
     * 判定是否为大数 ID 形态（16 位以上纯数字），即可能被 JS 精度截断的那类值。
     *
     * <p>供 Controller 的 SQL 兜底分支复用，确保「缓存归一」与「SQL 兜底」永远是同一个判定式。
     */
    public static boolean isBigDecimalId(String value) {
        return value != null && BIG_DECIMAL_ID.matcher(value).matches();
    }

    // ==================== 读：L1 → L2 ====================

    /**
     * 菜单列表 → JSON 字符串，用于写 Redis L2。
     *
     * <p>20261016-chenweihua：补上这层序列化。字段声明的是 {@code RedisTemplate<String, Object>}，
     * 但容器里注入的实际是 StringRedisTemplate —— 泛型擦除让 {@code StringRedisTemplate extends
     * RedisTemplate<String, String>} 在编译期可以赋给 {@code RedisTemplate<String, Object>}，
     * 于是 value 序列化器是 StringRedisSerializer，直接 set 一个 List 会抛
     * {@code ClassCastException: ArrayList cannot be cast to String}（被 catch 住只记 WARN，
     * 于是 L2 从来没写进去过，一直静默退化到 L1）。读端同样受害：get 回来的是 String，
     * {@code val instanceof List} 恒为 false，L2 也永远命中不了。两侧一起改成
     * 显式 JSON 收发，不动 bean 装配，避免波及其他用到该模板的地方。</p>
     *
     * @return JSON 字符串；序列化失败返回 null（调用方跳过写 L2，不影响 L1）
     */
    private String toJson(List<Map<String, Object>> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            log.warn("[MenuCompatCache] 菜单列表序列化失败，跳过 L2 写入", e);
            return null;
        }
    }

    /**
     * JSON 字符串 → 菜单列表，用于读 Redis L2。解析失败返回 null（视为未命中，回源 DB）。
     */
    private List<Map<String, Object>> fromJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (JsonProcessingException e) {
            log.warn("[MenuCompatCache] L2 缓存反序列化失败，按未命中处理", e);
            return null;
        }
    }

    /**
     * 获取指定菜单类型的菜单列表缓存。
     *
     * <p>读流程：L1 Caffeine → L2 Redis → Optional.empty()（回源 DB）
     *
     * @param type 菜单类型 ID（支持字符串形态，兼容大数精度丢失场景）
     * @return 缓存的菜单 Map 列表；未命中返回 {@link Optional#empty()}
     */
    public Optional<List<Map<String, Object>>> getMenuList(String type) {
        String key = normalizeKey(type);
        if (key == null || key.isEmpty()) {
            return Optional.empty();
        }

        // L1 Caffeine 优先
        List<Map<String, Object>> l1 = menuListCache.getIfPresent(key);
        if (l1 != null) {
            log.debug("[MenuCompatCache] getMenuList key={} hit=L1", key);
            return Optional.of(l1);
        }

        // L2 Redis 兜底
        String redisKey = KEY_PREFIX + key;
        try {
            Object val = redisTemplate.opsForValue().get(redisKey);
            if (val instanceof String json && !json.isBlank()) {
                List<Map<String, Object>> l2 = fromJson(json);
                if (l2 != null) {
                    log.debug("[MenuCompatCache] getMenuList key={} hit=L2, populating L1", key);
                    // 回填 L1，减少下次 Redis 交互
                    menuListCache.put(key, l2);
                    return Optional.of(l2);
                }
            }
        } catch (Exception e) {
            log.warn("[MenuCompatCache] getMenuList key={} Redis L2 failed", key, e);
        }

        return Optional.empty();
    }

    /**
     * 获取全菜单列表缓存（getAllMenus 用）。
     *
     * <p>读流程：L1 Caffeine → L2 Redis → Optional.empty()（回源 DB）
     */
    public Optional<List<Map<String, Object>>> getAllMenus() {
        // L1 优先
        List<Map<String, Object>> l1 = allMenusCache.getIfPresent(KEY_ALL);
        if (l1 != null) {
            log.debug("[MenuCompatCache] getAllMenus hit=L1");
            return Optional.of(l1);
        }

        // L2 Redis 兜底
        try {
            Object val = redisTemplate.opsForValue().get(KEY_ALL);
            if (val instanceof String json && !json.isBlank()) {
                List<Map<String, Object>> l2 = fromJson(json);
                if (l2 != null) {
                    log.debug("[MenuCompatCache] getAllMenus hit=L2, populating L1");
                    allMenusCache.put(KEY_ALL, l2);
                    return Optional.of(l2);
                }
            }
        } catch (Exception e) {
            log.warn("[MenuCompatCache] getAllMenus Redis L2 failed", e);
        }

        return Optional.empty();
    }

    // ==================== 写：L1 + L2 ====================

    /**
     * 写入指定菜单类型下的菜单列表缓存（同时写 L1 + L2）。
     */
    public void putMenuList(String type, List<Map<String, Object>> list) {
        String key = normalizeKey(type);
        if (key == null || key.isEmpty() || list == null) {
            return;
        }
        // L1
        menuListCache.put(key, list);
        // L2 Redis
        String redisKey = KEY_PREFIX + key;
        String json = toJson(list);
        if (json == null) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(redisKey, json, REDIS_TTL);
            log.debug("[MenuCompatCache] putMenuList key={} size={} written to L1+L2", key, list.size());
        } catch (Exception e) {
            log.warn("[MenuCompatCache] putMenuList key={} Redis L2 write failed", key, e);
        }
    }

    /**
     * 写入全菜单列表缓存（同时写 L1 + L2）。
     */
    public void putAllMenus(List<Map<String, Object>> list) {
        if (list == null) {
            return;
        }
        // L1
        allMenusCache.put(KEY_ALL, list);
        // L2 Redis
        String json = toJson(list);
        if (json == null) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(KEY_ALL, json, REDIS_TTL);
            log.debug("[MenuCompatCache] putAllMenus size={} written to L1+L2", list.size());
        } catch (Exception e) {
            log.warn("[MenuCompatCache] putAllMenus Redis L2 write failed", e);
        }
    }

    // ==================== 失效：L1 + L2 ====================

    /**
     * 使指定菜单类型下的菜单列表缓存失效（L1 + L2 同时清理）。
     *
     * <p>触发时机：saveMenu / delMenu / updateSort / copyAddMenuType 等写操作后
     *
     * @param typeId 菜单类型 ID，{@code null} 时不清任何 key（用 {@link #evictAllMenus()} 清全部）
     */
    public void evictMenuList(Long typeId) {
        if (typeId == null) {
            return;
        }
        // 与 getMenuList / putMenuList 用同一个归一化 key，否则精度丢失形态的条目清不掉（见 normalizeKey）
        String key = normalizeKey(String.valueOf(typeId));

        // L1
        menuListCache.invalidate(key);
        // L2 Redis
        try {
            redisTemplate.delete(KEY_PREFIX + key);
            log.info("[MenuCompatCache] evictMenuList key={} evicted from L1+L2", key);
        } catch (Exception e) {
            log.warn("[MenuCompatCache] evictMenuList key={} Redis L2 evict failed", key, e);
        }

        // 任何菜单变更都使全菜单缓存失效
        evictAllMenus();
    }

    /**
     * 使全菜单列表缓存失效（L1 + L2 同时清理）。
     */
    public void evictAllMenus() {
        // L1
        allMenusCache.invalidate(KEY_ALL);
        // L2 Redis
        try {
            redisTemplate.delete(KEY_ALL);
            log.info("[MenuCompatCache] evictAllMenus evicted from L1+L2");
        } catch (Exception e) {
            log.warn("[MenuCompatCache] evictAllMenus Redis L2 evict failed", e);
        }
    }

    /**
     * 清空全部缓存（L1 + L2，用于极端兜底）。
     *
     * @param ignored 兼容旧调用 signature（忽略此参数）
     */
    public void evict(Long ignored) {
        // L1 全清
        menuListCache.invalidateAll();
        allMenusCache.invalidateAll();

        // L2 全清（按前缀匹配）
        try {
            // 20261128-chenweihua：RedisTemplate.keys() 发的是 KEYS 命令（O(N) 阻塞 Redis 单线程），
            // 换成基于 SCAN 的 RedisUtils.keys（分批游标），语义不变但不再阻塞业务读写。
            var keys = org.flowengine.common.redis.utils.RedisUtils.keys(KEY_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            redisTemplate.delete(KEY_ALL);
            log.info("[MenuCompatCache] evict(all) cleared L1+L2 (keys pattern={}*)", KEY_PREFIX);
        } catch (Exception e) {
            log.warn("[MenuCompatCache] evict(all) Redis L2 clear failed", e);
        }
    }

    // ==================== 诊断 ====================

    /**
     * 获取缓存统计（用于诊断/监控）。
     */
    public String stats() {
        var s = menuListCache.stats();
        return String.format("L1-size=%d L1-hit=%d L1-miss=%d L1-hitRate=%.2f%%",
                menuListCache.estimatedSize(), s.hitCount(), s.missCount(), s.hitRate() * 100);
    }
}
