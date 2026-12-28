package org.flowengine.web.service;

import org.flowengine.workai.domain.service.AiRules;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 组织域 / 平台域只读 Action 查询服务（供 {@link OrgPlatformActionExtension} 经 Action Gateway 调用）。
 *
 * <p>覆盖 12 个只读动作：{@code org.dept.query / org.dept.list / org.tree.query / org.position.query /
 * org.post.list / org.role.query / org.user.query / org.user.detail / org.user.search /
 * org.user.role.query / platform.tenant.query / platform.quota.get}。</p>
 *
 * <p>查询口径与工作台能力处理器 {@code OaOrgCapabilities} / {@code OaPlatformCapabilities} 一致：
 * 除平台级跨租户的 {@code platform.tenant.query} 外，全部 SQL 强制 {@code tenant_id = :t} 过滤；
 * 所有入参走参数化查询，手机号脱敏复用 {@link AiRules#maskSensitive(String)}。
 * 权限、Schema、风险、审计与幂等由 Action Gateway 闸门统一承担，本类不做 RBAC。</p>
 */
@Service
public class OrgPlatformReadActionService {

    private static final DateTimeFormatter SPACE_MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NamedParameterJdbcTemplate jdbc;

    public OrgPlatformReadActionService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- org.dept.query ----------------

    public Map<String, Object> queryDept(String tenantId, Map<String, Object> args) {
        String action = "org.dept.query";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        Long parentId = optLong(action, args, "parentId");
        Long deptId = optLong(action, args, "deptId");
        String status = optStr(args, "status");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("parentId", parentId)
                .addValue("deptId", deptId)
                .addValue("status", status)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT dept_id, parent_id, dept_name, dept_code, leader, order_num, status "
                        + "FROM sys_dept WHERE del_flag = '0' AND tenant_id = :t "
                        + "AND (:kw = '' OR dept_name ILIKE :like OR COALESCE(dept_code, '') ILIKE :like) "
                        + "AND (CAST(:parentId AS BIGINT) IS NULL OR parent_id = :parentId) "
                        + "AND (CAST(:deptId AS BIGINT) IS NULL OR dept_id = :deptId) "
                        + "AND (:status = '' OR status = :status) "
                        + "ORDER BY order_num ASC NULLS LAST, dept_id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object parent = rs.getObject("parent_id");
                    Object leader = rs.getObject("leader");
                    return mapOf(
                            "deptId", String.valueOf(rs.getLong("dept_id")),
                            "parentId", parent == null ? null : String.valueOf(parent),
                            "deptName", rs.getString("dept_name"),
                            "deptCode", rs.getString("dept_code"),
                            "leader", leader == null ? null : String.valueOf(leader),
                            "orderNum", rs.getInt("order_num"),
                            "status", rs.getString("status"));
                });
        return result("items", rows);
    }

    // ---------------- org.dept.list ----------------

    public Map<String, Object> listDept(String tenantId, Map<String, Object> args) {
        String action = "org.dept.list";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT dept_id, parent_id, dept_name, dept_code, leader, order_num "
                        + "FROM sys_dept WHERE del_flag = '0' AND tenant_id = :t "
                        + "AND (:kw = '' OR dept_name ILIKE :like OR COALESCE(dept_code, '') ILIKE :like) "
                        + "ORDER BY order_num ASC NULLS LAST, dept_id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object parent = rs.getObject("parent_id");
                    Object leader = rs.getObject("leader");
                    return mapOf(
                            "deptId", String.valueOf(rs.getLong("dept_id")),
                            "parentId", parent == null ? null : String.valueOf(parent),
                            "deptName", rs.getString("dept_name"),
                            "deptCode", rs.getString("dept_code"),
                            "leader", leader == null ? null : String.valueOf(leader),
                            "orderNum", rs.getInt("order_num"));
                });
        return result("items", rows);
    }

    // ---------------- org.tree.query ----------------

    public Map<String, Object> queryTree(String tenantId, Map<String, Object> args) {
        String action = "org.tree.query";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        Long rootId = optLong(action, args, "rootId");
        if (rootId == null) {
            rootId = optLong(action, args, "parentId");
        }
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%");
        List<DeptNode> nodes = jdbc.query(
                "SELECT dept_id, parent_id, dept_name, dept_code, leader, order_num, status "
                        + "FROM sys_dept WHERE del_flag = '0' AND tenant_id = :t "
                        + "AND (:kw = '' OR dept_name ILIKE :like OR COALESCE(dept_code, '') ILIKE :like) "
                        + "ORDER BY order_num ASC NULLS LAST, dept_id ASC",
                p, (rs, i) -> {
                    Object parent = rs.getObject("parent_id");
                    Object leader = rs.getObject("leader");
                    return new DeptNode(rs.getLong("dept_id"),
                            parent == null ? null : rs.getLong("parent_id"),
                            mapOf(
                                    "deptId", String.valueOf(rs.getLong("dept_id")),
                                    "parentId", parent == null ? null : String.valueOf(parent),
                                    "deptName", rs.getString("dept_name"),
                                    "deptCode", rs.getString("dept_code"),
                                    "leader", leader == null ? null : String.valueOf(leader),
                                    "orderNum", rs.getInt("order_num"),
                                    "status", rs.getString("status")));
                });
        Map<Long, DeptNode> byId = new LinkedHashMap<>();
        for (DeptNode n : nodes) {
            byId.put(n.id, n);
        }
        List<DeptNode> roots = new ArrayList<>();
        for (DeptNode n : byId.values()) {
            DeptNode parent = (n.parentId == null || n.parentId == n.id) ? null : byId.get(n.parentId);
            if (parent != null) {
                parent.children.add(n);
            } else {
                roots.add(n);
            }
        }
        if (rootId != null) {
            DeptNode target = byId.get(rootId);
            if (target == null) {
                return result("items", List.of());
            }
            roots = new ArrayList<>();
            roots.add(target);
        }
        Set<Long> seen = new HashSet<>();
        int[] remaining = {limit};
        List<Map<String, Object>> items = new ArrayList<>();
        for (DeptNode root : roots) {
            if (remaining[0] <= 0) {
                break;
            }
            if (!seen.add(root.id)) {
                continue;
            }
            items.add(toTreeNode(root, seen, remaining));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", limit - remaining[0]);
        out.put("items", items);
        return out;
    }

    // ---------------- org.position.query ----------------

    public Map<String, Object> queryPosition(String tenantId, Map<String, Object> args) {
        String action = "org.position.query";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        Long postId = optLong(action, args, "postId");
        Long deptId = optLong(action, args, "deptId");
        String status = optStr(args, "status");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("postId", postId)
                .addValue("deptId", deptId)
                .addValue("status", status)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT post_id, dept_id, post_code, post_name, post_category, status, post_sort "
                        + "FROM sys_post WHERE tenant_id = :t "
                        + "AND (:kw = '' OR post_name ILIKE :like OR COALESCE(post_code, '') ILIKE :like) "
                        + "AND (CAST(:postId AS BIGINT) IS NULL OR post_id = :postId) "
                        + "AND (CAST(:deptId AS BIGINT) IS NULL OR dept_id = :deptId) "
                        + "AND (:status = '' OR status = :status) "
                        + "ORDER BY post_sort ASC, post_id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object dept = rs.getObject("dept_id");
                    return mapOf(
                            "postId", String.valueOf(rs.getLong("post_id")),
                            "deptId", dept == null ? null : String.valueOf(dept),
                            "postCode", rs.getString("post_code"),
                            "postName", rs.getString("post_name"),
                            "postCategory", rs.getString("post_category"),
                            "status", rs.getString("status"),
                            "postSort", rs.getInt("post_sort"));
                });
        return result("items", rows);
    }

    // ---------------- org.post.list ----------------

    public Map<String, Object> listPost(String tenantId, Map<String, Object> args) {
        String action = "org.post.list";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT post_id, dept_id, post_code, post_name, post_category, status "
                        + "FROM sys_post WHERE tenant_id = :t "
                        + "AND (:kw = '' OR post_name ILIKE :like OR COALESCE(post_code, '') ILIKE :like) "
                        + "ORDER BY post_sort ASC, post_id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object dept = rs.getObject("dept_id");
                    return mapOf(
                            "postId", String.valueOf(rs.getLong("post_id")),
                            "deptId", dept == null ? null : String.valueOf(dept),
                            "postCode", rs.getString("post_code"),
                            "postName", rs.getString("post_name"),
                            "postCategory", rs.getString("post_category"),
                            // 契约 org.post.list.output.json 约定 status 为 integer
                            "status", parseIntOrNull(rs.getString("status")));
                });
        return result("items", rows);
    }

    // ---------------- org.role.query ----------------

    public Map<String, Object> queryRole(String tenantId, Map<String, Object> args) {
        String action = "org.role.query";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        Long roleId = optLong(action, args, "roleId");
        String roleKey = optStr(args, "roleKey");
        String status = optStr(args, "status");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("roleId", roleId)
                .addValue("roleKey", roleKey)
                .addValue("likeKey", "%" + roleKey + "%")
                .addValue("status", status)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT role_id, role_name, role_key, role_sort, data_scope, status, remark "
                        + "FROM sys_role WHERE tenant_id = :t AND COALESCE(del_flag, '0') = '0' "
                        + "AND (:kw = '' OR role_name ILIKE :like OR role_key ILIKE :like) "
                        + "AND (CAST(:roleId AS BIGINT) IS NULL OR role_id = :roleId) "
                        + "AND (:roleKey = '' OR role_key ILIKE :likeKey) "
                        + "AND (:status = '' OR status = :status) "
                        + "ORDER BY role_sort ASC, role_id ASC LIMIT :lim",
                p, (rs, i) -> mapOf(
                        "roleId", String.valueOf(rs.getLong("role_id")),
                        "roleName", rs.getString("role_name"),
                        "roleKey", rs.getString("role_key"),
                        "roleSort", rs.getInt("role_sort"),
                        "dataScope", rs.getString("data_scope"),
                        "status", rs.getString("status"),
                        "remark", rs.getString("remark")));
        return result("items", rows);
    }

    // ---------------- org.user.query ----------------

    public Map<String, Object> queryUser(String tenantId, Map<String, Object> args) {
        String action = "org.user.query";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        Long deptId = optLong(action, args, "deptId");
        Long userId = optLong(action, args, "userId");
        String status = optStr(args, "status");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("deptId", deptId)
                .addValue("userId", userId)
                .addValue("status", status)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, d.dept_name, "
                        + "u.phonenumber, u.status, u.create_time FROM sys_user u "
                        + "LEFT JOIN sys_dept d ON d.dept_id = u.dept_id AND d.del_flag = '0' "
                        + "AND d.tenant_id = u.tenant_id "
                        + "WHERE u.del_flag = '0' AND u.tenant_id = :t "
                        + "AND (:kw = '' OR u.user_name ILIKE :like OR u.nick_name ILIKE :like "
                        + "OR COALESCE(u.phonenumber, '') ILIKE :like) "
                        + "AND (CAST(:deptId AS BIGINT) IS NULL OR u.dept_id = :deptId) "
                        + "AND (CAST(:userId AS BIGINT) IS NULL OR u.user_id = :userId) "
                        + "AND (:status = '' OR u.status = :status) "
                        + "ORDER BY u.user_id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object dept = rs.getObject("dept_id");
                    return mapOf(
                            "userId", String.valueOf(rs.getLong("user_id")),
                            "userName", rs.getString("user_name"),
                            "nickName", rs.getString("nick_name"),
                            "deptId", dept == null ? null : String.valueOf(dept),
                            "deptName", rs.getString("dept_name"),
                            "phone", AiRules.maskSensitive(rs.getString("phonenumber")),
                            "status", rs.getString("status"),
                            "createTime", fmtTimestamp(rs.getObject("create_time")));
                });
        return result("items", rows);
    }

    // ---------------- org.user.detail ----------------

    public Map<String, Object> getUserDetail(String tenantId, Map<String, Object> args) {
        String action = "org.user.detail";
        String t = requireTenant(action, tenantId);
        Long userId = optLong(action, args, "userId");
        if (userId == null) {
            throw new IllegalArgumentException("[" + action + "] 缺少必填参数: userId");
        }
        MapSqlParameterSource p = new MapSqlParameterSource("t", t).addValue("userId", userId);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, d.dept_name, "
                        + "u.phonenumber, u.status FROM sys_user u "
                        + "LEFT JOIN sys_dept d ON d.dept_id = u.dept_id AND d.del_flag = '0' "
                        + "AND d.tenant_id = u.tenant_id "
                        + "WHERE u.del_flag = '0' AND u.tenant_id = :t AND u.user_id = :userId LIMIT 1",
                p, (rs, i) -> {
                    Object dept = rs.getObject("dept_id");
                    return mapOf(
                            "userId", String.valueOf(rs.getLong("user_id")),
                            "userName", rs.getString("user_name"),
                            "nickName", rs.getString("nick_name"),
                            "deptId", dept == null ? null : String.valueOf(dept),
                            "deptName", rs.getString("dept_name"),
                            "phone", AiRules.maskSensitive(rs.getString("phonenumber")),
                            "status", rs.getString("status"));
                });
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("[" + action + "] 用户不存在: " + userId);
        }
        // 契约 org.user.detail.output.json 要求顶层平铺字段（不包在 items/user 里）
        return rows.get(0);
    }

    // ---------------- org.user.search ----------------

    public Map<String, Object> searchUser(String tenantId, Map<String, Object> args) {
        String action = "org.user.search";
        String t = requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        if (keyword.isEmpty()) {
            throw new IllegalArgumentException("[" + action + "] 缺少必填参数: keyword");
        }
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("like", "%" + keyword + "%")
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, u.phonenumber "
                        + "FROM sys_user u WHERE u.del_flag = '0' AND u.tenant_id = :t "
                        + "AND (u.user_name ILIKE :like OR u.nick_name ILIKE :like "
                        + "OR COALESCE(u.phonenumber, '') ILIKE :like) "
                        + "ORDER BY u.user_id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object dept = rs.getObject("dept_id");
                    return mapOf(
                            "userId", String.valueOf(rs.getLong("user_id")),
                            "userName", rs.getString("user_name"),
                            "nickName", rs.getString("nick_name"),
                            "deptId", dept == null ? null : String.valueOf(dept),
                            "phone", AiRules.maskSensitive(rs.getString("phonenumber")));
                });
        return result("users", rows);
    }

    // ---------------- org.user.role.query ----------------

    public Map<String, Object> queryUserRoles(String tenantId, Long currentUserId, Map<String, Object> args) {
        String action = "org.user.role.query";
        String t = requireTenant(action, tenantId);
        Long uid = optLong(action, args, "userId");
        if (uid == null) {
            uid = currentUserId;
        }
        if (uid == null) {
            throw new IllegalArgumentException("[" + action + "] 缺少必填参数: userId");
        }
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource("t", t)
                .addValue("uid", uid)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT r.role_id, r.role_name, r.role_key, r.status "
                        + "FROM sys_user_role ur "
                        + "JOIN sys_role r ON r.role_id = ur.role_id AND r.tenant_id = :t "
                        + "AND COALESCE(r.del_flag, '0') = '0' "
                        + "JOIN sys_user u ON u.user_id = ur.user_id AND u.tenant_id = :t "
                        + "AND u.del_flag = '0' "
                        + "WHERE ur.user_id = :uid ORDER BY r.role_sort ASC, r.role_id ASC LIMIT :lim",
                p, (rs, i) -> mapOf(
                        "roleId", String.valueOf(rs.getLong("role_id")),
                        "roleName", rs.getString("role_name"),
                        "roleKey", rs.getString("role_key"),
                        "status", rs.getString("status")));
        return result("items", rows);
    }

    // ---------------- platform.tenant.query ----------------

    public Map<String, Object> queryTenant(String tenantId, Map<String, Object> args) {
        String action = "platform.tenant.query";
        // 平台级跨租户治理读：不按 tenant_id 过滤租户行，但仍要求存在租户上下文（由网关租户隔离守卫保证）
        requireTenant(action, tenantId);
        String keyword = optStr(args, "keyword");
        String tenantFilter = optStr(args, "tenantId");
        Long id = optLong(action, args, "id");
        Long packageId = optLong(action, args, "packageId");
        String status = optStr(args, "status");
        int limit = limit(args);
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("kw", keyword)
                .addValue("like", "%" + keyword + "%")
                .addValue("tenantId", tenantFilter)
                .addValue("id", id)
                .addValue("packageId", packageId)
                .addValue("status", status)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT t.id, t.tenant_id, t.company_name, t.contact_user_name, t.contact_phone, t.package_id, "
                        // 20261228-ROOT-MERGE 修复：sys_tenant.account_count 为占位值（-1），改按 sys_user 实时统计有效账号数
                        + "(SELECT COUNT(*) FROM sys_user u WHERE u.tenant_id = t.tenant_id "
                        + "AND COALESCE(u.del_flag, '0') = '0') AS account_count, t.status, t.expire_time "
                        + "FROM sys_tenant t "
                        + "WHERE COALESCE(t.del_flag, '0') = '0' "
                        + "AND (:kw = '' OR t.company_name ILIKE :like OR COALESCE(t.contact_user_name, '') ILIKE :like) "
                        + "AND (:tenantId = '' OR t.tenant_id = :tenantId) "
                        + "AND (CAST(:id AS BIGINT) IS NULL OR t.id = :id) "
                        + "AND (CAST(:packageId AS BIGINT) IS NULL OR t.package_id = :packageId) "
                        + "AND (:status = '' OR t.status = :status) "
                        + "ORDER BY t.id ASC LIMIT :lim",
                p, (rs, i) -> {
                    Object packageIdVal = rs.getObject("package_id");
                    Object accountCountVal = rs.getObject("account_count");
                    return mapOf(
                            "id", String.valueOf(rs.getLong("id")),
                            "tenantId", rs.getString("tenant_id"),
                            "companyName", rs.getString("company_name"),
                            "contactUserName", rs.getString("contact_user_name"),
                            "contactPhone", AiRules.maskSensitive(rs.getString("contact_phone")),
                            "packageId", packageIdVal == null ? null : String.valueOf(packageIdVal),
                            "accountCount", accountCountVal instanceof Number n ? n.longValue() : accountCountVal,
                            "status", rs.getString("status"),
                            "expireTime", fmtTimestamp(rs.getObject("expire_time")));
                });
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", rows.size());
        out.put("items", new ArrayList<>(rows));
        return out;
    }

    // ---------------- platform.quota.get ----------------

    public Map<String, Object> getQuota(String tenantId, Map<String, Object> args) {
        String action = "platform.quota.get";
        String target = optStr(args, "tenantId");
        if (target.isEmpty() && tenantId != null) {
            target = tenantId.trim();
        }
        if (target.isEmpty()) {
            throw new IllegalArgumentException("[" + action + "] 缺少必填参数: tenantId");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", target);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT max_users, max_storage_mb, monthly_ai_tokens, rate_limit_per_minute, update_time "
                        + "FROM sys_tenant_quota WHERE tenant_id = :tenantId",
                new MapSqlParameterSource("tenantId", target), (rs, i) -> mapOf(
                        "maxUsers", rs.getLong("max_users"),
                        "maxStorageMb", rs.getLong("max_storage_mb"),
                        "monthlyAiTokens", rs.getLong("monthly_ai_tokens"),
                        "rateLimitPerMinute", rs.getInt("rate_limit_per_minute"),
                        "updateTime", fmtTimestamp(rs.getObject("update_time"))));
        if (rows.isEmpty()) {
            // 与 TenantQuotaStore.loadOrDefault 一致：未落库时返回默认不限制值，不写库、不报错
            out.put("maxUsers", -1L);
            out.put("maxStorageMb", -1L);
            out.put("monthlyAiTokens", -1L);
            out.put("rateLimitPerMinute", 600);
            out.put("persisted", false);
            return out;
        }
        Map<String, Object> row = rows.get(0);
        out.put("maxUsers", row.get("maxUsers"));
        out.put("maxStorageMb", row.get("maxStorageMb"));
        out.put("monthlyAiTokens", row.get("monthlyAiTokens"));
        out.put("rateLimitPerMinute", row.get("rateLimitPerMinute"));
        out.put("updateTime", row.get("updateTime"));
        out.put("persisted", true);
        return out;
    }

    // ---------------- helpers ----------------

    private static String requireTenant(String actionCode, String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少租户上下文: tenantId 不能为空");
        }
        return tenantId.trim();
    }

    private static String optStr(Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return "";
        }
        return String.valueOf(v).trim();
    }

    private static Long optLong(String actionCode, Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key);
        }
    }

    /** limit 默认 20，clamp 到 1..30（与 OaCapabilitySupport.limit 一致）。 */
    private static int limit(Map<String, Object> a) {
        Object v = a == null ? null : a.get("limit");
        int n = 20;
        if (v instanceof Number num) {
            n = num.intValue();
        } else if (v != null && String.valueOf(v).trim().matches("-?\\d+")) {
            n = Integer.parseInt(String.valueOf(v).trim());
        }
        return Math.max(1, Math.min(30, n));
    }

    private static Integer parseIntOrNull(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String fmtTimestamp(Object v) {
        if (v instanceof LocalDateTime t) {
            return SPACE_MINUTES.format(t);
        }
        if (v instanceof java.sql.Timestamp ts) {
            return SPACE_MINUTES.format(ts.toLocalDateTime());
        }
        if (v instanceof OffsetDateTime odt) {
            return SPACE_MINUTES.format(odt.toLocalDateTime());
        }
        return v == null ? null : String.valueOf(v);
    }

    private static Map<String, Object> result(String listKey, List<Map<String, Object>> items) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put(listKey, new ArrayList<>(items));
        return out;
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    // ---------------- tree node ----------------

    private static final class DeptNode {
        final long id;
        final Long parentId;
        final Map<String, Object> data;
        final List<DeptNode> children = new ArrayList<>();

        DeptNode(long id, Long parentId, Map<String, Object> data) {
            this.id = id;
            this.parentId = parentId;
            this.data = data;
        }
    }

    private static Map<String, Object> toTreeNode(DeptNode node, Set<Long> seen, int[] remaining) {
        remaining[0]--;
        Map<String, Object> out = new LinkedHashMap<>(node.data);
        List<Map<String, Object>> children = new ArrayList<>();
        for (DeptNode child : node.children) {
            if (remaining[0] <= 0) {
                break;
            }
            if (!seen.add(child.id)) {
                continue;
            }
            children.add(toTreeNode(child, seen, remaining));
        }
        out.put("children", children);
        return out;
    }
}
