package org.flowengine.web.service;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 租户配额持久化（D0-01-01）。平台级表，不参与租户行过滤。
 *
 * <p>所有查询/写入均以 {@code tenant_id} 为唯一键，避免跨租户误更新。
 * 配额值语义：{@code -1} 不限制；其余为非负数。</p>
 */
@Repository
public class TenantQuotaStore {

    private final NamedParameterJdbcTemplate jdbc;

    public TenantQuotaStore(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 读取配额；缺失时返回全不限制的默认对象（不写库）。 */
    public Map<String, Object> loadOrDefault(String tenantId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT max_users, max_storage_mb, monthly_ai_tokens, rate_limit_per_minute, update_time "
                        + "FROM sys_tenant_quota WHERE tenant_id = :tenantId",
                Map.of("tenantId", tenantId));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenantId);
        if (rows.isEmpty()) {
            out.put("maxUsers", -1L);
            out.put("maxStorageMb", -1L);
            out.put("monthlyAiTokens", -1L);
            out.put("rateLimitPerMinute", 600);
            out.put("persisted", false);
            return out;
        }
        Map<String, Object> row = rows.get(0);
        out.put("maxUsers", toLong(row.get("max_users"), -1L));
        out.put("maxStorageMb", toLong(row.get("max_storage_mb"), -1L));
        out.put("monthlyAiTokens", toLong(row.get("monthly_ai_tokens"), -1L));
        out.put("rateLimitPerMinute", toInt(row.get("rate_limit_per_minute"), 600));
        out.put("updateTime", row.get("update_time"));
        out.put("persisted", true);
        return out;
    }

    /** 创建租户时初始化配额记录；重复执行不覆盖现有配置。 */
    public void ensure(String tenantId, Long maxUsers) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("tenantId", tenantId)
                .addValue("maxUsers", maxUsers == null ? -1L : maxUsers);
        jdbc.update("INSERT INTO sys_tenant_quota (tenant_id, max_users) VALUES (:tenantId, :maxUsers) "
                + "ON CONFLICT (tenant_id) DO NOTHING", p);
    }

    /** 全量写入配额；同时同步 sys_tenant.account_count，保证现有用户名额校验同源。 */
    public void upsert(String tenantId, long maxUsers, long maxStorageMb,
                       long monthlyAiTokens, int rateLimitPerMinute, Long updatedBy) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("tenantId", tenantId)
                .addValue("maxUsers", maxUsers)
                .addValue("maxStorageMb", maxStorageMb)
                .addValue("monthlyAiTokens", monthlyAiTokens)
                .addValue("rateLimitPerMinute", rateLimitPerMinute)
                .addValue("updatedBy", updatedBy);
        jdbc.update("INSERT INTO sys_tenant_quota "
                + "(tenant_id, max_users, max_storage_mb, monthly_ai_tokens, rate_limit_per_minute, updated_by) "
                + "VALUES (:tenantId, :maxUsers, :maxStorageMb, :monthlyAiTokens, :rateLimitPerMinute, :updatedBy) "
                + "ON CONFLICT (tenant_id) DO UPDATE SET max_users = EXCLUDED.max_users, "
                + "max_storage_mb = EXCLUDED.max_storage_mb, monthly_ai_tokens = EXCLUDED.monthly_ai_tokens, "
                + "rate_limit_per_minute = EXCLUDED.rate_limit_per_minute, updated_by = EXCLUDED.updated_by, "
                + "update_time = NOW()", p);
        jdbc.update("UPDATE sys_tenant SET account_count = :maxUsers "
                + "WHERE tenant_id = :tenantId AND del_flag = '0'", p);
    }

    /** 当前租户启用用户数（软删除不计）。 */
    public long countActiveUsers(String tenantId) {
        Long n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE tenant_id = :tenantId AND del_flag = '0'",
                Map.of("tenantId", tenantId), Long.class);
        return n == null ? 0L : n;
    }

    /** 当前自然月 AI token 用量。 */
    public long sumMonthlyAiTokens(String tenantId) {
        Long n = jdbc.queryForObject(
                "SELECT COALESCE(SUM(total_tokens), 0) FROM fe_ai_run "
                        + "WHERE tenant_id = :tenantId AND create_time >= date_trunc('month', NOW())",
                Map.of("tenantId", tenantId), Long.class);
        return n == null ? 0L : n;
    }

    private static long toLong(Object value, long fallback) {
        return value instanceof Number number ? number.longValue() : fallback;
    }

    private static int toInt(Object value, int fallback) {
        return value instanceof Number number ? number.intValue() : fallback;
    }
}