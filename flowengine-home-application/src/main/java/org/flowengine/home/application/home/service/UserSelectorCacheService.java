package org.flowengine.home.application.home.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户选择器名单缓存。
 *
 * 依赖：RedisUtils（common-redis 静态工具）。
 * 被依赖：UserSelectorDesignService。
 * 约束：键名与 TTL 沿用旧 SysUserSelectorController，存量 Redis 数据可直接命中；
 *       缓存只存 ID 列表，人员展示字段一律回源 sys_user，避免个人敏感信息在缓存里留副本；
 *       Redis 异常一律降级为「未命中 / 不写入」，由调用方回源数据库。
 */
@Slf4j
@Service
public class UserSelectorCacheService {

    private static final String OFTEN_KEY = "design:selector:often:";
    private static final String FAVORITE_KEY = "design:selector:fav:";
    private static final String OFTEN_BACKFILL_KEY = "design:selector:often:backfilled:";
    private static final String FAVORITE_BACKFILL_KEY = "design:selector:fav:backfilled:";

    /** 与旧实现一致的 90 天有效期 */
    private static final Duration TTL = Duration.ofDays(90);

    /** 异常缓存最多取这些 ID，防止脏数据把批量查询打爆 */
    private static final int MAX_IDS = 200;

    /**
     * 读取名单 ID。
     *
     * @return null 表示未命中（含 Redis 异常）；空列表表示确实缓存了空名单
     */
    public List<String> getIds(String userId, boolean favorite) {
        Object cached;
        try {
            cached = RedisUtils.getCacheObject(key(userId, favorite));
        } catch (Exception e) {
            log.warn("[selector-cache] 读取缓存失败，回源数据库 userId={} favorite={}", userId, favorite, e);
            return null;
        }
        if (cached == null) {
            return null;
        }
        if (!(cached instanceof Collection<?> values)) {
            return null;
        }
        Set<String> ids = new LinkedHashSet<>();
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            try {
                ids.add(String.valueOf(Long.parseLong(String.valueOf(value).trim())));
            } catch (NumberFormatException e) {
                log.warn("[selector-cache] 忽略非法缓存 ID: {}", value);
            }
            if (ids.size() >= MAX_IDS) {
                break;
            }
        }
        return new ArrayList<>(ids);
    }

    /** 写入名单 ID；Redis 失败仅记日志，不影响数据库权威数据 */
    public void setIds(String userId, boolean favorite, List<String> ids) {
        List<Long> normalized = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String id : ids == null ? List.<String>of() : ids) {
            if (id == null || !seen.add(id)) {
                continue;
            }
            try {
                normalized.add(Long.parseLong(id.trim()));
            } catch (NumberFormatException e) {
                log.warn("[selector-cache] 忽略非法写入 ID: {}", id);
            }
        }
        try {
            // 写 List<Long> 而非 List<String>，保持与旧实现序列化形态一致
            RedisUtils.setCacheObject(key(userId, favorite), normalized, TTL);
        } catch (Exception e) {
            log.warn("[selector-cache] 写入缓存失败，数据库数据不受影响 userId={} favorite={}", userId, favorite, e);
        }
    }

    /** 是否需要把 Redis 存量名单回填数据库（每个用户每类名单只做一次） */
    public boolean shouldBackfill(String userId, boolean favorite) {
        try {
            return !Boolean.TRUE.equals(RedisUtils.getCacheObject(backfillKey(userId, favorite)));
        } catch (Exception e) {
            log.warn("[selector-cache] 读取回填标记失败 userId={} favorite={}", userId, favorite, e);
            return false;
        }
    }

    public void markBackfilled(String userId, boolean favorite) {
        try {
            RedisUtils.setCacheObject(backfillKey(userId, favorite), Boolean.TRUE, TTL);
        } catch (Exception e) {
            log.warn("[selector-cache] 写入回填标记失败 userId={} favorite={}", userId, favorite, e);
        }
    }

    private static String key(String userId, boolean favorite) {
        return (favorite ? FAVORITE_KEY : OFTEN_KEY) + userId;
    }

    private static String backfillKey(String userId, boolean favorite) {
        return (favorite ? FAVORITE_BACKFILL_KEY : OFTEN_BACKFILL_KEY) + userId;
    }
}
