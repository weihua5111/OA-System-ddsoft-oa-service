package org.flowengine.admin.web.admin;

import com.fasterxml.jackson.core.JsonProcessingException;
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

/**
 * MenuCompatController 的二级缓存（L1 Caffeine + L2 Redis）。
 *
 * <p>多实例部署下，Caffeine L1 是进程内缓存，各实例独立；
 * Redis L2 是分布式缓存，所有实例共享。读时 L1→L2→DB，写时两级同时失效。
 *
 * <p>缓存粒度：按菜单类型 typeId 缓存菜单列表 JSON 形态。
 * 菜单数据为租户/类型维度共享的元数据，没有用户维度，因此不需要按用户分缓存。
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

    /** L1 菜单列表缓存（key = menuTypeId，value = 该类型下的菜单 Map 列表） */
    private final Cache<String, List<Map<String, Object>>> menuListCache;

    /** L1 全菜单列表缓存（key 固定为 KEY_ALL，value = 全部菜单 Map 列表） */
    private final Cache<String, List<Map<String, Object>>> allMenusCache;

    // ==================== L2 Redis ====================

    private static final String KEY_PREFIX = "menu:compat:list:";
    private static final String KEY_ALL = "menu:compat:list:ALL";
    private static final Duration REDIS_TTL = Duration.ofMinutes(30);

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

    // ==================== 读：L1 → L2 ====================

    /**
     * 获取指定菜单类型的菜单列表缓存。
     *
     * <p>读流程：L1 Caffeine → L2 Redis → Optional.empty()（回源 DB）
     *
     * @param type 菜单类型 ID（支持字符串形态，兼容大数精度丢失场景）
     * @return 缓存的菜单 Map 列表；未命中返回 {@link Optional#empty()}
     */
    public Optional<List<Map<String, Object>>> getMenuList(String type) {
        if (type == null) {
            return Optional.empty();
        }

        // L1 Caffeine 优先
        List<Map<String, Object>> l1 = menuListCache.getIfPresent(type);
        if (l1 != null) {
            log.debug("[MenuCompatCache] getMenuList type={} hit=L1", type);
            return Optional.of(l1);
        }

        // L2 Redis 兜底
        String redisKey = KEY_PREFIX + type;
        try {
            Object val = redisTemplate.opsForValue().get(redisKey);
            if (val instanceof List) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> l2 = (List<Map<String, Object>>) val;
                log.debug("[MenuCompatCache] getMenuList type={} hit=L2, populating L1", type);
                // 回填 L1，减少下次 Redis 交互
                menuListCache.put(type, l2);
                return Optional.of(l2);
            }
        } catch (Exception e) {
            log.warn("[MenuCompatCache] getMenuList type={} Redis L2 failed", type, e);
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
            if (val instanceof List) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> l2 = (List<Map<String, Object>>) val;
                log.debug("[MenuCompatCache] getAllMenus hit=L2, populating L1");
                allMenusCache.put(KEY_ALL, l2);
                return Optional.of(l2);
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
        if (type == null || list == null) {
            return;
        }
        // L1
        menuListCache.put(type, list);
        // L2 Redis
        String redisKey = KEY_PREFIX + type;
        try {
            redisTemplate.opsForValue().set(redisKey, list, REDIS_TTL);
            log.debug("[MenuCompatCache] putMenuList type={} size={} written to L1+L2", type, list.size());
        } catch (Exception e) {
            log.warn("[MenuCompatCache] putMenuList type={} Redis L2 write failed", type, e);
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
        try {
            redisTemplate.opsForValue().set(KEY_ALL, list, REDIS_TTL);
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
     * @param typeId 菜单类型 ID，{@code null} 时不清任何 key（用 {@link #evictAllMenuLists()} 清全部）
     */
    public void evictMenuList(Long typeId) {
        if (typeId == null) {
            return;
        }
        String typeIdStr = String.valueOf(typeId);

        // L1
        menuListCache.invalidate(typeIdStr);
        // L2 Redis
        try {
            redisTemplate.delete(KEY_PREFIX + typeIdStr);
            log.info("[MenuCompatCache] evictMenuList typeId={} evicted from L1+L2", typeIdStr);
        } catch (Exception e) {
            log.warn("[MenuCompatCache] evictMenuList typeId={} Redis L2 evict failed", typeIdStr, e);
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
            var keys = redisTemplate.keys(KEY_PREFIX + "*");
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
