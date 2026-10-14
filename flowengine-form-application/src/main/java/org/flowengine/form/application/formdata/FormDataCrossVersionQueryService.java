package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 20261013-chenweihua: 跨版本查询服务（批次 B7 / F7.1）
 *
 * <p>「一版本一表」架构的直接后果：想看某个表单<b>所有版本</b>的历史数据，
 * 必须逐版本查表再合并。本服务负责这件事。</p>
 *
 * <p><b>为什么默认只查当前版本</b>（方案 RK2）：版本数随时间线性增长，
 * 每加一个版本就多一张表，UNION 的表数量随之增长，PG 的执行计划随之劣化。
 * 全版本查询必须显式请求，且带超时保护。</p>
 *
 * <p><b>超时语义</b>：单版本超过 {@link #PER_VERSION_TIMEOUT_MS} 未返回时，
 * <b>放弃该版本并把 partial 置 true</b>，而不是整体失败。
 * 理由：用户要的是"看看历史数据"，少给几个版本仍有用；
 * 整体报错则一个字都看不到。用户能从 {@code partial:true} 知道数据不完整。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormDataCrossVersionQueryService {

    /** 单版本查询超时（毫秒） */
    public static final long PER_VERSION_TIMEOUT_MS = 3_000L;

    /** 硬上限：不允许一次 UNION 超过这么多版本，防止构造出超大查询 */
    public static final int MAX_VERSIONS = 20;

    /** 分页硬上限 */
    private static final int MAX_PAGE_SIZE = 500;

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final FormDataDataScopeResolver dataScopeResolver;
    /** 20261014-chenweihua: 退役字段裁剪复用单版本查询的同一出口（F7.2 契约不因视图不同而分叉） */
    private final FormDataQueryService queryService;

    /** 超时保护的线程池：daemon 且有界，查询超时不会拖垮整个应用 */
    private final ExecutorService executor = Executors.newFixedThreadPool(
        Math.min(Runtime.getRuntime().availableProcessors(), 4),
        r -> {
            Thread t = new Thread(r, "formdata-cross-version");
            // 🔴 必须 daemon：否则这个线程池会让 JVM 无法退出，
            //   开发期重启服务会挂住等它结束
            t.setDaemon(true);
            return t;
        });

    /**
     * 跨版本分页查询。
     *
     * @param formKey  表单 key
     * @param versions 要查的版本列表；为空时只查当前激活版本
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页行数
     * @param scope    数据权限档位（null 走默认的"本部门"）
     * @return rows / total / versionStats / partial
     */
    public Map<String, Object> query(String formKey, List<Integer> versions,
                                     Integer pageNum, Integer pageSize, FormDataScopeEnum scope) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (formKey == null || formKey.isBlank()) {
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            result.put("versionStats", Collections.emptyList());
            result.put("partial", false);
            return result;
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);

        List<Integer> targetVersions = resolveVersions(safeKey, versions);
        if (targetVersions.isEmpty()) {
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            result.put("versionStats", Collections.emptyList());
            result.put("partial", false);
            return result;
        }

        // 🔴 deniesAll 必须在触库前短路：
        //   空 deptIds 直接拼进 IN () 会被忽略，过滤条件整个丢掉 = 放全公司。
        FormDataScopeFilter filter = dataScopeResolver.resolve(scope);
        if (filter.deniesAll()) {
            log.info("[CrossVersionQuery] 数据权限拒绝全部（deniesAll）formKey={}, scope={}",
                safeKey, filter.scope());
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            result.put("versionStats", Collections.emptyList());
            result.put("partial", false);
            return result;
        }

        int page = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int size = (pageSize == null || pageSize < 1) ? 20 : Math.min(pageSize, MAX_PAGE_SIZE);
        int offset = (page - 1) * size;

        List<Map<String, Object>> allRows = new ArrayList<>();
        List<Map<String, Object>> versionStats = new ArrayList<>();
        boolean partial = false;
        long deadline = System.currentTimeMillis() + PER_VERSION_TIMEOUT_MS * targetVersions.size();

        for (Integer version : targetVersions) {
            String tableName = tableManager.getTableName(safeKey, version);
            if (tableName == null) {
                // 版本不存在 → 跳过（不是错误）。用户要的可能是"到目前为止的所有版本"，
                // 中间某个版本没建表是完全正常的。
                log.debug("[CrossVersionQuery] 跳过不存在的版本 formKey={}, version={}", safeKey, version);
                continue;
            }
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                partial = true;
                log.warn("[CrossVersionQuery] 整体超时，剩余版本已跳过 formKey={}, version={}", safeKey, version);
                break;
            }
            Future<VersionResult> future = executor.submit(
                () -> queryOneVersion(tableName, safeKey, version, filter));
            try {
                VersionResult vr = future.get(remaining, TimeUnit.MILLISECONDS);
                allRows.addAll(vr.rows());
                versionStats.add(Map.of("version", version, "count", vr.total()));
            } catch (TimeoutException te) {
                // 🔴 必须 cancel，否则超时线程仍在后台跑 SQL，累积后会拖垮 DB
                future.cancel(true);
                partial = true;
                log.warn("[CrossVersionQuery] 版本超时已跳过 formKey={}, version={}, timeoutMs={}",
                    safeKey, version, PER_VERSION_TIMEOUT_MS);
            } catch (Exception e) {
                future.cancel(true);
                partial = true;
                log.error("[CrossVersionQuery] 版本查询失败已跳过 formKey={}, version={}", safeKey, version, e);
            }
        }

        // 合并后统一分页（先排序再切片，保证跨版本的分页是稳定的）
        allRows.sort((a, b) -> {
            Object ta = a.get("__sort_ts");
            Object tb = b.get("__sort_ts");
            String sa = ta == null ? "" : ta.toString();
            String sb = tb == null ? "" : tb.toString();
            // 倒序：新数据在前
            return sb.compareTo(sa);
        });
        int total = allRows.size();
        List<Map<String, Object>> pageRows = new ArrayList<>();
        for (int i = offset; i < Math.min(offset + size, total); i++) {
            Map<String, Object> row = new LinkedHashMap<>(allRows.get(i));
            row.remove("__sort_ts");
            pageRows.add(row);
        }

        result.put("rows", pageRows);
        result.put("total", total);
        result.put("versionStats", versionStats);
        result.put("partial", partial);
        return result;
    }

    /** 单版本的查询结果（行 + 该版本总行数） */
    private record VersionResult(List<Map<String, Object>> rows, long total) {
    }

    /**
     * 查单个版本。
     *
     * @param limit 单版本取数上限：防止某个版本有几百万行时把内存打爆。
     *              跨版本查询是"看个大概"的场景，宁可截断也不能 OOM。
     */
    private VersionResult queryOneVersion(String tableName, String formKey, int version,
                                          FormDataScopeFilter filter) {
        int perVersionLimit = MAX_PAGE_SIZE * 10;
        List<String> where = new ArrayList<>();
        where.add("del_flag = 0");
        List<Object> args = new ArrayList<>();
        appendScopeCondition(where, args, filter);

        String whereSql = String.join(" AND ", where);
        Long total;
        try {
            total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tableName)
                    + " WHERE " + whereSql, Long.class, args.toArray());
        } catch (Exception e) {
            throw new IllegalStateException("count 失败: " + e.getMessage(), e);
        }

        List<Map<String, Object>> rows;
        try {
            // 🔴 JdbcTemplate 没有 (String, Object[], 追加参数...) 重载：
            //    queryForList(sql, args.toArray(), limit) 会把 args 数组当成「一个参数」
            //    再追加 limit —— 占位符与参数数量错位，dept_id IN (?) 拿到的是整个数组，
            //    PG 直接报 bad SQL grammar。追加参数必须先并入同一个数组再传。
            List<Object> pageArgs = new ArrayList<>(args);
            pageArgs.add(perVersionLimit);
            rows = jdbcTemplate.queryForList(
                "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                    + " WHERE " + whereSql
                    + " ORDER BY update_time DESC NULLS LAST, id DESC"
                    + " LIMIT ?::int", pageArgs.toArray());
        } catch (Exception e) {
            throw new IllegalStateException("查询失败: " + e.getMessage(), e);
        }
        // 20261014-chenweihua: 退役字段裁剪 + f_ext 兜底列剔除，走与单版本查询同一出口。
        // F7.2/A10 的契约对「全部版本」视图同样成立——删了的组件不能只在切到全部版本时又冒出来；
        // f_ext 以 f_ 开头，前端数据页按行 key 并集推导列，不排除就多一列永远为 null 的列。
        rows = queryService.trimRetiredFields(tableName, rows);
        // 打一个排序用的隐藏列：跨版本时 create_time/update_time 可能是 String 也可能是 Timestamp
        for (Map<String, Object> r : rows) {
            Object ts = r.get("update_time");
            if (ts == null) ts = r.get("create_time");
            r.put("__sort_ts", ts == null ? "" : ts.toString());
            r.put("__version", version);
        }
        return new VersionResult(rows, total == null ? 0L : total);
    }

    /**
     * 把数据权限翻译成 WHERE 片段。
     *
     * <p>🔴 只在这里拼 dept_id / starter 条件。任何绕过本方法的查询都等于无数据权限 ——
     * 所以本方法是数据权限<b>唯一</b>的 SQL 出口。</p>
     */
    void appendScopeCondition(List<String> where, List<Object> args, FormDataScopeFilter filter) {
        if (filter.unlimited()) {
            return;
        }
        if (filter.filterByDept()) {
            // ⚠️ 此处 deptIds 必非空（deniesAll 已在调用方短路），
            //    但仍用占位符逐个拼接而不是拼字符串，避免注入与转义问题
            List<String> ph = new ArrayList<>();
            for (String d : filter.deptIds()) {
                ph.add("?");
                args.add(d);
            }
            // 🔴 dept_id 可能为 NULL 的历史行也要可见？
            //    不 —— NULL 部门的数据无法判定归属，放行等于给脏数据开后门。
            where.add("dept_id IN (" + String.join(", ", ph) + ")");
            return;
        }
        if (filter.filterByStarter()) {
            String starter = filter.starterValue();
            if (starter != null) {
                where.add("starter = ?");
                args.add(starter);
                return;
            }
            // 拿不到用户名：只能退化到 create_by（同样是用户名语义）
            where.add("1 = 0");
        }
    }

    /**
     * 解析要查的版本列表。
     *
     * <p>不传时只查当前激活版本（默认安全，避免版本多时劣化）。</p>
     */
    private List<Integer> resolveVersions(String formKey, List<Integer> versions) {
        if (versions == null || versions.isEmpty()) {
            Integer current = currentVersion(formKey);
            return current == null ? Collections.emptyList() : List.of(current);
        }
        List<Integer> filtered = new ArrayList<>();
        for (Integer v : versions) {
            if (v != null && v > 0 && !filtered.contains(v)) {
                filtered.add(v);
            }
            if (filtered.size() >= MAX_VERSIONS) {
                log.warn("[CrossVersionQuery] 版本数超上限，仅取前 {} 个 formKey={}", MAX_VERSIONS, formKey);
                break;
            }
        }
        return filtered;
    }

    private Integer currentVersion(String formKey) {
        try {
            List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT form_version FROM fe_frm_physical_table"
                    + " WHERE form_key = ? AND status = 1 ORDER BY form_version DESC LIMIT 1",
                formKey);
            if (list.isEmpty() || list.get(0).get("form_version") == null) {
                return null;
            }
            return ((Number) list.get(0).get("form_version")).intValue();
        } catch (Exception e) {
            log.warn("[CrossVersionQuery] 查当前版本失败 formKey={}: {}", formKey, e.getMessage());
            return null;
        }
    }
}
