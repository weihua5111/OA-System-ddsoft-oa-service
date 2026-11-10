package org.flowengine.superform.application.table;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 物理表列名缓存。
 * <p>
 * 20261110-chenweihua：实例列表/搜索项要先知道主表物理表**真实存在哪些列**
 * （配置里选中的字段可能还没在物理表落过列，硬拼进 SQL 会让整个列表 500），
 * 这个列名来自 pg_catalog，每次都查代价不小。
 * <p>
 * 缓存带来的代价是「表单新增字段后要等 TTL 到期才显示」，
 * 所以配套提供 {@link #invalidate(String)} 与「刷新字段」接口，
 * 用户改完表单点一下就能立刻生效 —— 性能与即时性两头都要。
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SuperFormColumnCache {

    /** 缓存有效期（毫秒）：5 分钟 */
    private static final long TTL_MILLIS = 5 * 60 * 1000L;

    private final JdbcTemplate jdbcTemplate;

    /** 表名 → 缓存条目 */
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    /**
     * 取物理表的列名（带缓存）。
     *
     * @param tableName 物理表名；为空时返回空集合
     * @return 列名集合（不可变）
     */
    public Set<String> columnsOf(String tableName) {
        if (StringUtils.isBlank(tableName)) {
            return Set.of();
        }
        CacheEntry entry = cache.get(tableName);
        long now = System.currentTimeMillis();
        if (entry != null && now - entry.loadedAt() < TTL_MILLIS) {
            return entry.columns();
        }
        Set<String> columns = loadColumns(tableName);
        cache.put(tableName, new CacheEntry(columns, now));
        return columns;
    }

    /** 让某张表的列名缓存失效（下次读取时重新查库） */
    public void invalidate(String tableName) {
        if (StringUtils.isNotBlank(tableName)) {
            cache.remove(tableName);
        }
    }

    /** 清空全部列名缓存 */
    public void invalidateAll() {
        cache.clear();
    }

    /** 真正查库拿列名 */
    private Set<String> loadColumns(String tableName) {
        try {
            List<String> columns = jdbcTemplate.queryForList(
                    "SELECT a.attname FROM pg_catalog.pg_attribute a"
                            + " WHERE a.attrelid = to_regclass(?::text) AND a.attnum > 0 AND NOT a.attisdropped",
                    String.class, tableName);
            return Set.copyOf(columns);
        } catch (Exception e) {
            // 表还不存在（首次保存前）时 pg_catalog 查不到，交给上层按「无列」处理
            log.warn("[SuperFormColumnCache] 读取物理表列名失败, table={}", tableName, e);
            return Set.of();
        }
    }

    /** 缓存条目：列名 + 载入时刻 */
    private record CacheEntry(Set<String> columns, long loadedAt) {
    }
}
