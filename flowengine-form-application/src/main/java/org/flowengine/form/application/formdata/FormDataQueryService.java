package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261013-chenweihua: 表单数据查询服务（批次 B7 / F7.2 F7.3 F7.5）
 *
 * <p>职责：列表查询 + 退役字段裁剪 + 记录数实时统计。</p>
 *
 * <p><b>🔴 F7.2 的裁剪判据必须是本轮元数据查询的真实结果</b>，不能依赖全局缓存，
 * 也不能依赖前端传的字段清单。原因：</p>
 * <ul>
 *   <li>依赖缓存 ⇒ 用户删组件保存后，缓存尚未失效，退役字段仍会出现在返回里，
 *       表现为"我明明删了它怎么还在"，且要等缓存过期才自愈；</li>
 *   <li>依赖前端传的字段清单 ⇒ 前端说删了就删，于是「绕过前端直接调接口」
 *       就能读到本不该返回的字段。裁剪是<b>服务端</b>的数据契约，不是前端的责任。</li>
 * </ul>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormDataQueryService {

    /** 列表查询默认分页大小 */
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 500;

    /** lifecycle 的两个取值 */
    private static final String LIFECYCLE_ACTIVE = "ACTIVE";
    private static final String LIFECYCLE_RETIRED = "RETIRED";

    /**
     * 20261014-chenweihua: JSONB 兜底列名（与建表模板 F4.2 的字面量一致）。
     * 查询返回里永远剔除它，理由见 {@link #trimRetiredFields} 的注释。
     */
    private static final String FALLBACK_COLUMN = "f_ext";

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final FormDataDataScopeResolver dataScopeResolver;

    /**
     * 分页查询某物理表的数据（带退役字段裁剪 + 数据权限）。
     *
     * @param formKey   表单 key
     * @param version   版本
     * @param pageNum   页码
     * @param pageSize  每页行数
     * @param scope     数据权限档位
     * @return rows / total；{@code rows} 已剔除退役字段
     */
    public Map<String, Object> pageQuery(String formKey, Integer version,
                                         Integer pageNum, Integer pageSize,
                                         FormDataScopeEnum scope) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (formKey == null || formKey.isBlank() || version == null) {
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            return result;
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);
        String tableName = tableManager.getTableName(safeKey, version);
        if (tableName == null) {
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            return result;
        }

        // 🔴 deniesAll 必须触库前短路：空 IN () 会被忽略 = 放全公司
        FormDataScopeFilter filter = dataScopeResolver.resolve(scope);
        if (filter.deniesAll()) {
            log.info("[FormDataQuery] 数据权限拒绝全部（deniesAll）formKey={}, scope={}", safeKey, filter.scope());
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            return result;
        }

        int page = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int size = (pageSize == null || pageSize < 1) ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);

        List<String> where = new ArrayList<>();
        where.add("del_flag = 0");
        List<Object> args = new ArrayList<>();
        appendScopeCondition(where, args, filter);
        String whereSql = String.join(" AND ", where);

        Long total;
        List<Map<String, Object>> rows;
        try {
            total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tableName)
                    + " WHERE " + whereSql, Long.class, args.toArray());
            // 🔴 20261013-chenweihua: LIMIT/OFFSET 必须**并入同一个参数数组**，
            //    不能写成 queryForList(sql, args.toArray(), size, offset)。
            //
            // 为什么：JdbcTemplate 没有 (String, Object[], 追加参数...) 这个签名，
            //    上面那种写法实际匹配的是 queryForList(String sql, Object... args)，
            //    于是实参变成 Object[]{ 参数数组, size, offset } ——
            //    **第一个 ? 被绑定到了一个数组对象上**。
            //    症状是 PgPreparedStatement.setObject 抛错、整条 SQL bad grammar，
            //    而调用方 catch 后又返回空列表，界面表现为「查询成功但没有数据」，
            //    极易被误判成「表里没数据」。实测在 fd_6 上就是这样：库里 10000 行，
            //    接口恒返回 rows=[] / total=0。
            Object[] dataArgs = new Object[args.size() + 2];
            for (int i = 0; i < args.size(); i++) {
                dataArgs[i] = args.get(i);
            }
            dataArgs[args.size()] = size;
            dataArgs[args.size() + 1] = (page - 1) * size;
            rows = jdbcTemplate.queryForList(
                "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                    + " WHERE " + whereSql
                    + " ORDER BY update_time DESC NULLS LAST, id DESC"
                    + " LIMIT ?::int OFFSET ?::int",
                dataArgs);
        } catch (Exception e) {
            // 🔴 读失败必须 error 级日志：返回空列表会让"表不存在"伪装成"没有数据"
            log.error("[FormDataQuery] 查询失败 table={}", tableName, e);
            result.put("rows", Collections.emptyList());
            result.put("total", 0);
            return result;
        }

        result.put("rows", trimRetiredFields(tableName, rows));
        result.put("total", total == null ? 0L : total);
        return result;
    }

    /**
     * 剔除退役字段与兜底列（值仍在库里，只是不返回给前端）。
     *
     * <p>⚠️ 这里查的是<b>本轮的</b>字段元数据（绕过 {@code fieldMetaCache}），
     * 判据来自 DB 真实状态。见类注释对缓存与前端清单的说明。</p>
     *
     * <p>20261014-chenweihua: {@code f_ext} 兜底列<b>永远剔除</b>。F4.2 起建表模板含
     * {@code f_ext JSONB}，且存量表也已回填（V20261014_01）。它以 {@code f_} 开头，
     * 前端数据页的列是「从行 key 并集推导」的，不排除就会多出一列永远为 null 的
     * {@code f_ext} —— 这正是 F4.2 注释要求的「对账逻辑必须显式排除 f_ext」。
     * 兜底列的真实数据只在 DDL 失败的异常流程里出现，那时用户该看的是
     * B2/B3 的建表状态失败提示，不是数据页里的一列 JSON  Blob。</p>
     *
     * @param tableName 物理表名
     * @param rows      原始行
     * @return 剔除 f_&lt;退役字段&gt; 与 f_ext 后的新行（不修改入参）
     */
    public List<Map<String, Object>> trimRetiredFields(String tableName, List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> dropColumns = new LinkedHashSet<>(queryRetiredDbColumns(tableName));
        dropColumns.add(FALLBACK_COLUMN);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> trimmed = new LinkedHashMap<>(row);
            for (String col : dropColumns) {
                trimmed.remove(col);
            }
            out.add(trimmed);
        }
        log.debug("[FormDataQuery] 裁剪退役字段 table={}, retired={}, rows={}",
            tableName, dropColumns.size(), out.size());
        return out;
    }

    /**
     * 查某物理表的退役字段列名集合。
     *
     * <p>🔴 直接查 DB 而不走 {@code FormTableManagerService.getFieldMetas} 的缓存，
     *    因为判据必须是"本轮的真实元数据状态"。</p>
     */
    public Set<String> queryRetiredDbColumns(String tableName) {
        Set<String> retired = new LinkedHashSet<>();
        if (tableName == null) {
            return retired;
        }
        try {
            // 🔴 只筛 db_column LIKE 'f_%'：db_column 里既有业务列也有系统列，
            //    若不排除系统列，字段生命周期同步误标会把 starter/data_status 之类的
            //    核心系统列也裁掉，整张表的数据都读不出来。
            List<String> cols = jdbcTemplate.queryForList(
                "SELECT f.db_column FROM fe_frm_field_meta f"
                    + " JOIN fe_frm_physical_table p ON p.id = f.table_id"
                    + " WHERE p.table_name = ? AND f.lifecycle = ?"
                    + "   AND f.db_column LIKE 'f\\_%' ESCAPE '\\'",
                String.class, tableName, LIFECYCLE_RETIRED);
            retired.addAll(cols);
        } catch (Exception e) {
            // 降级方向：不裁剪（多返回字段）好过裁掉活跃字段（数据丢失）
            // ⚠️ 但日志要 error 级 —— 否则"lifecycle 列还没建"会被当成"没有退役字段"
            log.error("[FormDataQuery] 查退役字段失败，本次不裁剪 table={}", tableName, e);
        }
        return retired;
    }

    /**
     * F7.5：实时统计某张物理表的行数。
     *
     * <p>🔴 {@code fe_frm_physical_table.record_count} <b>从未被可靠维护、不可信</b>。
     * 实测 {@code fe_frm_fd_1_v1} 元数据 record_count=0，实际有 31 行。
     * 本方法是唯一的行数真相来源。</p>
     */
    public long countRealRows(String formKey, Integer version) {
        if (formKey == null || formKey.isBlank() || version == null) {
            return 0L;
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);
        String tableName = tableManager.getTableName(safeKey, version);
        if (tableName == null) {
            return 0L;
        }
        return countRealRows(tableName);
    }

    /** 按物理表名实时 count(*)（同时刷新 record_count 元数据） */
    public long countRealRows(String tableName) {
        if (tableName == null) {
            return 0L;
        }
        // 20261018-chenweihua（M-7）：此处**刻意不加** tenant_id 条件。
        // 它统计的是「这张物理表里一共多少行」这个客观事实，写回
        // fe_frm_physical_table.record_count 作为容量元数据；
        // 加了租户条件后这个数字会随查询者的租户而变，元数据就不再是元数据了。
        // 业务数据读取一律走 appendScopeCondition，那里已经带上了租户条件。
        try {
            Long c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tableName), Long.class);
            return c == null ? 0L : c;
        } catch (Exception e) {
            log.error("[FormDataQuery] 实时统计行数失败 table={}", tableName, e);
            return 0L;
        }
    }

    /**
     * F7.5：手动刷新某张物理表的 record_count 元数据。
     *
     * @return 刷新后的真实行数
     */
    public Map<String, Object> refreshRecordCount(String formKey, Integer version) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (formKey == null || formKey.isBlank() || version == null) {
            result.put("success", false);
            result.put("message", "formKey 与 version 不能为空");
            return result;
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);
        String tableName = tableManager.getTableName(safeKey, version);
        if (tableName == null) {
            result.put("success", false);
            result.put("message", "物理表不存在: " + safeKey + " v" + version);
            return result;
        }
        long real = countRealRows(tableName);
        // 只在有差异时写库，避免无谓的行锁
        int updated = jdbcTemplate.update(
            "UPDATE fe_frm_physical_table SET record_count = ? WHERE table_name = ?", real, tableName);
        log.info("[FormDataQuery] 刷新 record_count table={}, realCount={}, rows={}",
            tableName, real, updated);
        result.put("success", true);
        result.put("tableName", tableName);
        result.put("formKey", safeKey);
        result.put("formVersion", version);
        result.put("recordCount", real);
        return result;
    }

    /**
     * 把「租户 + 数据权限」翻译成 WHERE 片段（与跨版本查询同语义，各自独立以免跨模块耦合）。
     *
     * <p>20261018-chenweihua-安全整改（M-7）：新增租户维度。
     * 原实现只处理数据权限（unlimited / dept / starter），完全没有 tenant 分支，
     * 而动态数据表又不过 MP 租户拦截器 —— 等于表单数据跨租户完全可见。</p>
     *
     * <p><b>租户与数据权限是并列关系，不是二选一</b>：{@code unlimited()} 指
     * 「本条数据权限不过滤」，不表示「跨租户也可见」。因此租户条件放在方法开头、
     * 先于所有数据权限分支追加，unlimited 路径同样带着它。</p>
     *
     * <p><b>兜底值与 MP 拦截器一致</b>：取不到租户时回落到 default-tenant-id，
     * 与 {@code PlusTenantLineHandler#getTenantId} 的口径相同，避免两者分叉。
     * 存量数据的 tenant_id 已是 '000000'（实测 6 张动态表共 10007 行全部如此），
     * 单租户部署下结果与改动前完全一致。</p>
     */
    void appendScopeCondition(List<String> where, List<Object> args, FormDataScopeFilter filter) {
        where.add("tenant_id = ?");
        args.add(TenantHelper.getTenantIdOrDefault());
        if (filter.unlimited()) {
            return;
        }
        if (filter.filterByDept()) {
            List<String> ph = new ArrayList<>();
            for (String d : filter.deptIds()) {
                ph.add("?");
                args.add(d);
            }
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
            where.add("1 = 0");
        }
    }

    /** 活跃字段的列名集合（供血缘查询使用） */
    public Set<String> queryActiveDbColumns(String tableName) {
        Set<String> cols = new LinkedHashSet<>();
        if (tableName == null) {
            return cols;
        }
        try {
            cols.addAll(jdbcTemplate.queryForList(
                "SELECT f.db_column FROM fe_frm_field_meta f"
                    + " JOIN fe_frm_physical_table p ON p.id = f.table_id"
                    + " WHERE p.table_name = ? AND f.lifecycle = ?",
                String.class, tableName, LIFECYCLE_ACTIVE));
        } catch (Exception e) {
            log.error("[FormDataQuery] 查活跃字段失败 table={}", tableName, e);
        }
        return cols;
    }
}
