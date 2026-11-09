package org.flowengine.superform.application.table;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 超级表格行级增删改查
 * <p>
 * 行数据写在超级表单域的专属物理表 fe_sf_tbl_&lt;configId&gt; 里，不进任何现有表。
 * 表结构由 SuperFormTableSchemaService 建好，此处只做动态 SQL 的拼装与执行，
 * 列名一律取自列定义快照（白名单），值一律参数化绑定。
 *
 * 20261108-chenweihua：新增超级表格行级增删改查。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SuperFormTableDataService {

    /** 单页最大条数：分页必须有上限 */
    public static final int MAX_LIMIT = 200;

    private final JdbcTemplate jdbcTemplate;

    /**
     * 读物理表行（主表表单的物理表用）。
     * <p>
     * 20261109-chenweihua：主表表单的物理表与超级表格的物理表都是「运行期动态表名 + 动态列」，
     * 所以取数都归到本服务（动态表 SQL 的唯一出处），避免同一套拼串逻辑散落在两个服务里。
     * <p>
     * 列名只来自调用方给的白名单（已确认物理表里存在），值一律 ? 绑定；
     * bizKeys 为空表示按搜索条件扫描（带上限，避免全表扫），非空表示按业务键批量取值。
     *
     * @param tableName  物理表名
     * @param columnNames 列名白名单（不含业务键列，业务键列固定取）
     * @param conditions 搜索条件（列名 → 值），列名必须来自白名单
     * @param bizKeys    业务键集合；为空表示按条件扫描
     * @param scanLimit  按条件扫描时的条数上限
     */
    public List<Map<String, Object>> queryRows(String tableName, List<String> columnNames,
                                               Map<String, String> conditions, List<String> bizKeys, int scanLimit) {
        StringBuilder sql = new StringBuilder("SELECT ").append(BIZ_KEY_COLUMN);
        for (String column : columnNames) {
            sql.append(", ").append(SuperFormTableSchemaService.quoteIdent(column));
        }
        sql.append(" FROM ").append(SuperFormTableSchemaService.quoteIdent(tableName))
           .append(" WHERE del_flag = 0 ");
        List<Object> args = new ArrayList<>();
        for (Map.Entry<String, String> entry : conditions.entrySet()) {
            // 动态列可能是数值/日期类型，ILIKE 只对文本有意义，统一转文本再比
            sql.append(" AND ").append(SuperFormTableSchemaService.quoteIdent(entry.getKey()))
               .append("::text ILIKE ? ESCAPE '\\'");
            args.add("%" + escapeLike(entry.getValue()) + "%");
        }
        if (bizKeys != null && !bizKeys.isEmpty()) {
            sql.append(" AND ").append(BIZ_KEY_COLUMN).append(" IN (")
               .append(String.join(",", Collections.nCopies(bizKeys.size(), "?"))).append(")");
            args.addAll(bizKeys);
        } else {
            // 按条件扫描：封顶防全表扫
            sql.append(" LIMIT ").append(Math.max(1, scanLimit));
        }
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    /** 物理表业务键列（实例行与表单数据的关联键） */
    private static final String BIZ_KEY_COLUMN = "biz_key";

    /**
     * 分页查询行。
     *
     * @param tableName 物理表名
     * @param columns   列定义快照
     * @param instanceId 实例ID
     * @param page      页码（从1开始）
     * @param limit     每页条数
     * @param keyword   关键字（对文本类列做 OR LIKE）
     * @param sortField 排序字段（必须是列白名单内的字段，否则回落 id）
     * @param sortOrder asc / desc
     * @param filters   按列过滤条件（列名 → 值），只有列白名单内的列才会生效
     */
    public Map<String, Object> page(String tableName, List<SuperFormTableSchemaService.ColumnDef> columns,
                                    Long instanceId, int page, int limit, String keyword,
                                    String sortField, String sortOrder, Map<String, String> filters) {
        int safeLimit = Math.min(Math.max(limit, 1), MAX_LIMIT);
        int safePage = Math.max(page, 1);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("records", List.of());
        result.put("total", 0L);

        // 用 StringBuilder：过滤条件是按列追加的，字符串拼接每次都会新建对象
        StringBuilder where = new StringBuilder(" WHERE instance_id = ? AND del_flag = 0 ");
        List<Object> args = new ArrayList<>();
        args.add(instanceId);

        if (StringUtils.isNotBlank(keyword)) {
            String searchClause = buildKeywordClause(columns, keyword, args);
            if (searchClause != null) {
                where.append(" AND (").append(searchClause).append(") ");
            }
        }

        appendFilterClause(columns, filters, where, args);

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + SuperFormTableSchemaService.quoteIdent(tableName) + where,
                Long.class, args.toArray());
        if (total == null || total == 0) {
            return result;
        }

        String orderColumn = resolveSortColumn(columns, sortField);
        String orderDir = "desc".equalsIgnoreCase(sortOrder) ? "DESC" : "ASC";
        String sql = "SELECT " + selectColumnList(columns) + " FROM "
                     + SuperFormTableSchemaService.quoteIdent(tableName) + where
                     + " ORDER BY " + SuperFormTableSchemaService.quoteIdent(orderColumn) + " " + orderDir
                     + " LIMIT ? OFFSET ?";
        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(safeLimit);
        queryArgs.add((safePage - 1) * safeLimit);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, queryArgs.toArray());
        result.put("records", rows);
        result.put("total", total);
        return result;
    }

    /**
     * 新增一行，返回新行ID。
     * <p>
     * 只写列白名单内的业务列——请求里带了不在快照里的键直接忽略，
     * 否则前端多传一个字段就能往物理表塞任意列。
     */
    public long add(String tableName, List<SuperFormTableSchemaService.ColumnDef> columns,
                    Long instanceId, Map<String, Object> data) {
        Map<String, Object> values = filterWritable(columns, data);
        List<String> columnNames = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();
        List<Object> args = new ArrayList<>();

        long rowId = nextId();
        columnNames.add("id");
        placeholders.add("?");
        args.add(rowId);

        columnNames.add("instance_id");
        placeholders.add("?");
        args.add(instanceId);

        for (Map.Entry<String, Object> entry : values.entrySet()) {
            columnNames.add(entry.getKey());
            placeholders.add("?");
            args.add(entry.getValue());
        }

        String userId = LoginHelper.getUserIdStr();
        columnNames.add("create_by");
        placeholders.add("?");
        args.add(userId);
        columnNames.add("create_time");
        placeholders.add("?");
        args.add(Timestamp.valueOf(LocalDateTime.now()));
        columnNames.add("update_by");
        placeholders.add("?");
        args.add(userId);
        columnNames.add("update_time");
        placeholders.add("?");
        args.add(Timestamp.valueOf(LocalDateTime.now()));
        columnNames.add("del_flag");
        placeholders.add("?");
        args.add(0);

        String sql = "INSERT INTO " + SuperFormTableSchemaService.quoteIdent(tableName)
                     + " (" + String.join(", ", columnNames) + ") VALUES (" + String.join(", ", placeholders) + ")";
        jdbcTemplate.update(sql, args.toArray());
        return rowId;
    }

    /**
     * 修改一行（限定实例维度）。
     * <p>
     * WHERE 里带上 instance_id：只改本实例的行，命中 0 行即视为不存在。
     */
    public void edit(String tableName, List<SuperFormTableSchemaService.ColumnDef> columns,
                     Long instanceId, Long rowId, Map<String, Object> data) {
        Map<String, Object> values = filterWritable(columns, data);
        if (values.isEmpty()) {
            return;
        }
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            sets.add(SuperFormTableSchemaService.quoteIdent(entry.getKey()) + " = ?");
            args.add(entry.getValue());
        }
        sets.add("update_by = ?");
        args.add(LoginHelper.getUserIdStr());
        sets.add("update_time = ?");
        args.add(Timestamp.valueOf(LocalDateTime.now()));

        String sql = "UPDATE " + SuperFormTableSchemaService.quoteIdent(tableName)
                     + " SET " + String.join(", ", sets)
                     + " WHERE id = ? AND instance_id = ? AND del_flag = 0";
        args.add(rowId);
        args.add(instanceId);
        int rows = jdbcTemplate.update(sql, args.toArray());
        if (rows == 0) {
            throw new ServiceException("数据不存在或已被删除");
        }
    }

    /**
     * 取一行的创建人（权限判定用：协作人只能改自己创建的行）。
     * <p>
     * 20261109-chenweihua：行不存在返回 null，调用方按「无权限」处理，
     * 不在这里抛异常 —— 表名、实例、行号都可能来自 URL，错误信息由调用方给更贴切。
     */
    public String creatorOf(String tableName, Long instanceId, Long rowId) {
        List<String> creators = jdbcTemplate.queryForList(
                "SELECT create_by FROM " + SuperFormTableSchemaService.quoteIdent(tableName)
                        + " WHERE id = ? AND instance_id = ? AND del_flag = 0",
                String.class, rowId, instanceId);
        return creators.isEmpty() ? null : creators.get(0);
    }

    /**
     * 批量逻辑删除（限定实例维度）
     */
    public int delete(String tableName, Long instanceId, List<Long> rowIds) {
        if (rowIds == null || rowIds.isEmpty()) {
            throw new ServiceException("请选择要删除的数据");
        }
        String placeholders = String.join(",", rowIds.stream().map(id -> "?").toList());
        String sql = "UPDATE " + SuperFormTableSchemaService.quoteIdent(tableName)
                     + " SET del_flag = 1, update_time = ?"
                     + " WHERE id IN (" + placeholders + ") AND instance_id = ? AND del_flag = 0";
        List<Object> args = new ArrayList<>();
        args.add(Timestamp.valueOf(LocalDateTime.now()));
        args.addAll(rowIds);
        args.add(instanceId);
        return jdbcTemplate.update(sql, args.toArray());
    }

    /**
     * 显式列清单：禁 SELECT *（规范要求），且列集合只由快照决定，
     * 避免 avue 配置里塞了奇怪列名时被 SELECT * 带出来。
     */
    private String selectColumnList(List<SuperFormTableSchemaService.ColumnDef> columns) {
        StringBuilder sb = new StringBuilder("id, instance_id");
        for (SuperFormTableSchemaService.ColumnDef def : columns) {
            sb.append(", ").append(SuperFormTableSchemaService.quoteIdent(def.prop()));
        }
        sb.append(", create_by, create_time, update_by, update_time, del_flag, tenant_id");
        return sb.toString();
    }

    /**
     * 过滤出可写的业务列。
     * <p>
     * 系统列（id / instance_id / 审计列 / del_flag）不在快照里，
     * 因此天然被挡在门外；快照里不存在的键同样忽略。
     */
    private Map<String, Object> filterWritable(List<SuperFormTableSchemaService.ColumnDef> columns,
                                               Map<String, Object> data) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (data == null || data.isEmpty()) {
            return values;
        }
        for (SuperFormTableSchemaService.ColumnDef def : columns) {
            if (!data.containsKey(def.prop())) {
                continue;
            }
            // 值为 null 也要写入：这是"把字段清空"的唯一途径，
            // 若在这里跳过，用户就没法把已填的字段改回空。
            Object value = data.get(def.prop());
            values.put(def.prop(), value == null ? null : convertWrite(value, def.dbType()));
        }
        return values;
    }

    /** 关键字条件：对文本类列做 OR LIKE；参数化绑定 */
    private String buildKeywordClause(List<SuperFormTableSchemaService.ColumnDef> columns,
                                       String keyword, List<Object> args) {
        StringBuilder clause = new StringBuilder();
        for (SuperFormTableSchemaService.ColumnDef def : columns) {
            if (!"VARCHAR(255)".equals(def.dbType()) && !"TEXT".equals(def.dbType())) {
                continue;
            }
            if (clause.length() > 0) {
                clause.append(" OR ");
            }
            clause.append(SuperFormTableSchemaService.quoteIdent(def.prop()))
                  .append(" LIKE ? ESCAPE '\\'");
            args.add("%" + escapeLike(keyword) + "%");
        }
        return clause.length() == 0 ? null : clause.toString();
    }

    /**
     * 按列过滤（复用 avue 搜索栏的条件）。
     * <p>
     * 20261108-chenweihua：过滤条件来自前端，必须先过列白名单——
     * 否则等于让请求拼出任意列的查询条件。
     * <p>
     * 文本类列用 LIKE（与 avue 搜索框的模糊匹配一致）；
     * 数值列用等值（PG 里 {@code bigint ~~ unknown} 会直接报错，不能对数值列用 LIKE）。
     */
    private void appendFilterClause(List<SuperFormTableSchemaService.ColumnDef> columns,
                                    Map<String, String> filters, StringBuilder where, List<Object> args) {
        if (filters == null || filters.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : filters.entrySet()) {
            String value = entry.getValue();
            if (StringUtils.isBlank(value)) {
                continue;
            }
            SuperFormTableSchemaService.ColumnDef target = null;
            for (SuperFormTableSchemaService.ColumnDef candidate : columns) {
                if (candidate.prop().equals(entry.getKey())) {
                    target = candidate;
                    break;
                }
            }
            if (target == null) {
                // 不在列快照里的键直接忽略，不拼进 SQL
                continue;
            }
            where.append(" AND ").append(SuperFormTableSchemaService.quoteIdent(target.prop()));
            if ("VARCHAR(255)".equals(target.dbType()) || "TEXT".equals(target.dbType())) {
                where.append(" LIKE ? ESCAPE '\\'");
                args.add("%" + escapeLike(value.trim()) + "%");
            } else if ("NUMERIC(20,6)".equals(target.dbType())) {
                where.append(" = ?");
                args.add(convertWrite(value.trim(), target.dbType()));
            } else {
                where.append(" = ?");
                args.add(value.trim());
            }
        }
    }

    /** 排序字段必须是快照内的列，否则回落 id（雪花单调，排序稳定不漏行） */
    private String resolveSortColumn(List<SuperFormTableSchemaService.ColumnDef> columns, String sortField) {
        if (StringUtils.isNotBlank(sortField)) {
            for (SuperFormTableSchemaService.ColumnDef def : columns) {
                if (def.prop().equals(sortField)) {
                    return sortField;
                }
            }
        }
        return "id";
    }

    /** 写侧转换：数值列按 BigDecimal 写入，避免字符串隐式转换在 PG 报错 */
    private Object convertWrite(Object value, String dbType) {
        if ("NUMERIC(20,6)".equals(dbType)) {
            if (value instanceof Number number) {
                return BigDecimal.valueOf(number.doubleValue());
            }
            try {
                return new BigDecimal(value.toString().trim());
            } catch (NumberFormatException e) {
                throw new ServiceException("数值字段格式错误：" + value);
            }
        }
        if ("JSONB".equals(dbType) && !(value instanceof String)) {
            return value.toString();
        }
        return value;
    }

    /** LIKE 通配符转义：用户搜 % / _ / \ 时按字面量匹配 */
    private String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 生成行ID。
     * <p>
     * 用雪花算法保持与项目其它表一致，且天然单调递增（分页排序键依赖这个性质）。
     */
    private long nextId() {
        return com.baomidou.mybatisplus.core.toolkit.IdWorker.getId();
    }
}
