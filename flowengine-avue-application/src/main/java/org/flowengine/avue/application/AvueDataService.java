package org.flowengine.avue.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.support.AvueInstanceColumnService;
import org.flowengine.avue.application.support.AvueSubmitContext;
import org.flowengine.avue.application.support.AvueSubmitHook;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 20261003-chenweihua：Avue 表格的数据执行器（R2-3 的地基）
 * <p>
 * 安全红线（不可绕过）：
 * 1. configId 不接受真实表名，只能经绑定表解析出物理表名；
 * 2. 只有 fe_frm_field_meta 登记过的列能出现在 SQL 标识符里，用户输入只用于在白名单中查表；
 * 3. 所有值一律参数绑定，标识符一律 quoteIdent；
 * 4. 流程系统列只读取、不写入（写入时因不在字段白名单中而被自然剔除）；
 * 5. 分页上限 200、排序字段必须命中白名单，否则忽略（防注入 + 防全表扫）；
 * 6. 数据级权限按 row_scope 拼 create_by / dept_id，二者都是物理表现成列，无需加列。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvueDataService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final long DEFAULT_PAGE_SIZE = 20;

    /** 除业务列外固定读取的系统列（供行标识与实例列展示） */
    private static final Set<String> FIXED_READ_COLUMNS = Set.of(
            "id", "inst_id", "create_by", "create_time", "update_by", "update_time",
            "data_status", "business_status", "step_id", "starter", "submit_time", "dept_id");

    /** 需要按数值比较的 dbType（不用 LIKE，避免隐式转换导致索引失效） */
    private static final Set<String> NUMERIC_DB_TYPES = Set.of("NUMERIC", "BIGINT", "INT", "SMALLINT");

    private final AvueBindingService bindingService;
    private final AvueTableMetaService tableMetaService;
    private final AvueInstanceColumnService instanceColumnService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final List<AvueSubmitHook> submitHooks;

    /**
     * 分页查询
     *
     * @param configId  表格配置 ID
     * @param current   页码（从 1 开始）
     * @param size      每页条数（上限 200）
     * @param params    搜索条件（key 为列 prop，非法 key 忽略）
     * @param sortField 排序字段（prop 或系统列，非法则忽略）
     * @param sortOrder asc / desc
     */
    public Map<String, Object> page(String configId, long current, long size,
                                    Map<String, Object> params, String sortField, String sortOrder) {
        Target target = resolveTarget(configId);
        long pageSize = Math.min(size <= 0 ? DEFAULT_PAGE_SIZE : size, MAX_PAGE_SIZE);
        long offset = Math.max(current - 1, 0) * pageSize;

        List<String> selectColumns = buildSelectColumns(target.meta);
        StringBuilder where = new StringBuilder(" WHERE del_flag = 0 ");
        List<Object> args = new ArrayList<>();
        appendRowScope(target.binding, where, args);
        appendSearch(target.meta, params, where, args);

        String orderBy = buildOrderBy(target.meta, sortField, sortOrder);
        String columnSql = String.join(", ", selectColumns.stream()
                .map(FormTableManagerService::quoteIdent).toArray(String[]::new));
        String tableSql = FormTableManagerService.quoteIdent(target.meta.getTableName());

        String countSql = "SELECT COUNT(*) FROM " + tableSql + where;
        long total = queryCount(countSql, args);

        String dataSql = "SELECT " + columnSql + " FROM " + tableSql + where + orderBy + " LIMIT ? OFFSET ?";
        List<Object> dataArgs = new ArrayList<>(args);
        dataArgs.add(pageSize);
        dataArgs.add(offset);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(dataSql, dataArgs.toArray());

        List<Map<String, Object>> records = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            records.add(toPropRow(row, target.meta));
        }
        mergeInstanceColumns(target, records);

        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("records", records);
        result.put("total", total);
        return result;
    }

    /**
     * 查单行（按物理表主键）
     */
    public Map<String, Object> get(String configId, String rowId) {
        Target target = resolveTarget(configId);
        long id = parseRowId(rowId);
        String columnSql = String.join(", ", buildSelectColumns(target.meta).stream()
                .map(FormTableManagerService::quoteIdent).toArray(String[]::new));
        String sql = "SELECT " + columnSql + " FROM " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " WHERE id = ? AND del_flag = 0 LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, id);
        if (rows.isEmpty()) {
            throw new ServiceException("数据不存在或已被删除");
        }
        return toPropRow(rows.get(0), target.meta);
    }

    /**
     * 新增一行，并按绑定行为分发（crud 直存 / freeflow、process 交给钩子）
     *
     * @return {rowId, instId}
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> add(String configId, Map<String, Object> data) {
        Target target = resolveTarget(configId);
        Map<String, Object> values = filterWritable(data, target.meta);
        String instId = UUID.randomUUID().toString();
        String userId = LoginHelper.getUserIdStr();
        Long deptId = LoginHelper.getDeptId();
        LocalDateTime now = LocalDateTime.now();

        List<String> columns = new ArrayList<>(values.keySet());
        columns.add("inst_id");
        columns.add("form_key");
        columns.add("form_version");
        columns.add("starter");
        columns.add("dept_id");
        columns.add("create_by");
        columns.add("create_time");
        columns.add("update_time");
        columns.add("del_flag");

        List<Object> args = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();
        for (String column : values.keySet()) {
            args.add(values.get(column));
            placeholders.add(castPlaceholder(target.meta.getByColumn(column)));
        }
        args.add(instId);
        placeholders.add("?");
        args.add(target.meta.getFormKey());
        placeholders.add("?");
        args.add(target.meta.getFormVersion());
        placeholders.add("?::int");
        args.add(userId);
        placeholders.add("?");
        args.add(deptId == null ? null : String.valueOf(deptId));
        placeholders.add("?");
        args.add(userId);
        placeholders.add("?");
        args.add(now);
        placeholders.add("?::timestamp");
        args.add(now);
        placeholders.add("?::timestamp");
        args.add(0);
        placeholders.add("?::smallint");

        String columnSql = String.join(", ", columns.stream()
                .map(FormTableManagerService::quoteIdent).toArray(String[]::new));
        String sql = "INSERT INTO " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " (" + columnSql + ") VALUES (" + String.join(", ", placeholders) + ") RETURNING id";
        Long rowId = jdbcTemplate.queryForObject(sql, Long.class, args.toArray());
        if (rowId == null) {
            throw new ServiceException("新增失败");
        }

        // 行为 B/C 在这里交给钩子：与业务行同事务，钩子失败则行一并回滚
        String behavior = target.binding.getAddBehavior();
        if (!"crud".equals(behavior)) {
            AvueSubmitContext context = new AvueSubmitContext()
                    .setConfigId(configId)
                    .setRowId(String.valueOf(rowId))
                    .setInstId(instId)
                    .setFormKey(target.meta.getFormKey())
                    .setFormVersion(target.meta.getFormVersion())
                    .setTableName(target.meta.getTableName())
                    .setProcKey(target.binding.getProcKey())
                    .setData(values)
                    .setTitle(readTitle(data));
            if (data.get("_freeflow") instanceof Map<?, ?> freeflow) {
                context.setTargetUsers(readUsers(freeflow.get("targetUsers")))
                        .setCcUsers(readUsers(freeflow.get("ccUsers")));
            }
            AvueSubmitHook hook = findHook(behavior);
            hook.afterSubmit(context);
        }

        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("rowId", String.valueOf(rowId));
        result.put("instId", instId);
        return result;
    }

    /**
     * 修改一行（只更新字段白名单内的列）
     */
    @Transactional(rollbackFor = Exception.class)
    public void edit(String configId, String rowId, Map<String, Object> data) {
        Target target = resolveTarget(configId);
        long id = parseRowId(rowId);
        Map<String, Object> values = filterWritable(data, target.meta);
        if (values.isEmpty()) {
            return;
        }
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            sets.add(FormTableManagerService.quoteIdent(entry.getKey()) + " = "
                    + castPlaceholder(target.meta.getByColumn(entry.getKey())));
            args.add(entry.getValue());
        }
        sets.add("update_by = ?");
        args.add(LoginHelper.getUserIdStr());
        sets.add("update_time = ?::timestamp");
        args.add(LocalDateTime.now());
        args.add(id);
        String sql = "UPDATE " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " SET " + String.join(", ", sets) + " WHERE id = ? AND del_flag = 0";
        int rows = jdbcTemplate.update(sql, args.toArray());
        if (rows == 0) {
            throw new ServiceException("数据不存在或已被删除");
        }
    }

    /**
     * 批量逻辑删除
     */
    @Transactional(rollbackFor = Exception.class)
    public int delete(String configId, List<String> rowIds) {
        Target target = resolveTarget(configId);
        List<Long> ids = new ArrayList<>();
        for (String rowId : rowIds) {
            ids.add(parseRowId(rowId));
        }
        if (ids.isEmpty()) {
            throw new ServiceException("请选择要删除的数据");
        }
        String placeholders = String.join(",", ids.stream().map(i -> "?").toArray(String[]::new));
        String sql = "UPDATE " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " SET del_flag = 1, update_time = ?::timestamp WHERE id IN ("
                + placeholders + ") AND del_flag = 0";
        List<Object> args = new ArrayList<>();
        args.add(LocalDateTime.now());
        args.addAll(ids);
        return jdbcTemplate.update(sql, args.toArray());
    }

    // ===================== 内部实现 =====================

    private Target resolveTarget(String configId) {
        if (StringUtils.isBlank(configId)) {
            throw new ServiceException("配置ID不能为空");
        }
        FeAvueBinding binding = bindingService.resolve(configId);
        if (binding == null || StringUtils.isBlank(binding.getBindType()) || "none".equals(binding.getBindType())) {
            throw new ServiceException("该表格尚未绑定数据来源，请先在配置器中绑定表单");
        }
        AvueTableMetaService.TableMeta meta = tableMetaService.resolve(binding.getFormKey(), binding.getFormVersion());
        if (meta == null || meta.getFields().isEmpty()) {
            throw new ServiceException("绑定的表单尚未发布生成物理表：" + binding.getFormKey());
        }
        return new Target(binding, meta);
    }

    private List<String> buildSelectColumns(AvueTableMetaService.TableMeta meta) {
        List<String> columns = new ArrayList<>();
        for (FrmFieldMetaPO field : meta.getFields()) {
            if (field.getDbColumn() != null) {
                columns.add(field.getDbColumn());
            }
        }
        columns.addAll(FIXED_READ_COLUMNS);
        return columns;
    }

    /**
     * 数据可见范围：self 只看自己建的，dept 看本部门，all 不过滤
     */
    private void appendRowScope(FeAvueBinding binding, StringBuilder where, List<Object> args) {
        String scope = binding.getRowScope();
        if ("dept".equals(scope)) {
            where.append(" AND dept_id = ? ");
            Long deptId = LoginHelper.getDeptId();
            args.add(deptId == null ? "" : String.valueOf(deptId));
        } else if (!"all".equals(scope)) {
            where.append(" AND create_by = ? ");
            args.add(LoginHelper.getUserIdStr());
        }
    }

    private void appendSearch(AvueTableMetaService.TableMeta meta, Map<String, Object> params,
                              StringBuilder where, List<Object> args) {
        if (params == null || params.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key == null || key.startsWith("_") || value == null) {
                continue;
            }
            if (value instanceof String str && str.isBlank()) {
                continue;
            }
            FrmFieldMetaPO field = meta.getByField(key);
            if (field == null) {
                field = meta.getByColumn(key);
            }
            // 不在白名单里的搜索字段直接忽略：既不报错也不拼进 SQL
            if (field == null) {
                log.debug("[AvueData] 忽略非法搜索字段: {}", key);
                continue;
            }
            String dbType = field.getDbType() == null ? "" : field.getDbType().toUpperCase(Locale.ROOT);
            where.append(" AND ").append(FormTableManagerService.quoteIdent(field.getDbColumn()));
            if (NUMERIC_DB_TYPES.contains(dbType) && !(value instanceof String str && !isNumeric(str))) {
                where.append(" = ").append(castPlaceholder(field));
                args.add(value);
            } else {
                // LIKE 模式转义：用户搜 % / _ / \ 时按字面量匹配，避免通配符注入与误匹配
                where.append(" LIKE ? ESCAPE '\\' ");
                args.add("%" + escapeLike(String.valueOf(value)) + "%");
            }
        }
    }

    private String buildOrderBy(AvueTableMetaService.TableMeta meta, String sortField, String sortOrder) {
        String column = null;
        if (StringUtils.isNotBlank(sortField)) {
            FrmFieldMetaPO field = meta.getByField(sortField);
            if (field == null) {
                field = meta.getByColumn(sortField);
            }
            if (field != null) {
                column = field.getDbColumn();
            } else if (FIXED_READ_COLUMNS.contains(sortField)) {
                column = sortField;
            }
        }
        if (column == null) {
            column = "create_time";
        }
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        return " ORDER BY " + FormTableManagerService.quoteIdent(column) + (asc ? " ASC " : " DESC ");
    }

    private long queryCount(String sql, List<Object> args) {
        Long total = jdbcTemplate.queryForObject(sql, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    /**
     * 物理列 → prop 行（前端只认 prop 与 id/inst_id 等系统键）
     */
    private Map<String, Object> toPropRow(Map<String, Object> row, AvueTableMetaService.TableMeta meta) {
        Map<String, Object> out = new LinkedHashMap<>(row.size());
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String column = entry.getKey();
            Object value = entry.getValue();
            FrmFieldMetaPO field = meta.getByColumn(column);
            String key = field != null ? field.getFieldName() : column;
            // 雪花主键超 JS 安全整数范围，统一转字符串
            if ("id".equals(column) && value != null) {
                out.put(key, value.toString());
                continue;
            }
            out.put(key, convertRead(value, field));
        }
        return out;
    }

    /**
     * 读侧转换：jsonb 列还原为对象，时间列转字符串，避免前端收到不可序列化的值
     */
    private Object convertRead(Object value, FrmFieldMetaPO field) {
        if (value == null) {
            return null;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().toString();
        }
        if (field != null && "JSONB".equalsIgnoreCase(field.getDbType()) && value instanceof String text) {
            if (text.isBlank()) {
                return null;
            }
            try {
                return objectMapper.readValue(text, Object.class);
            } catch (Exception e) {
                return text;
            }
        }
        return value;
    }

    /**
     * 只保留字段白名单内的写入列；系统列因不在白名单中而被自然剔除
     *
     * @return 物理列名 → 值
     */
    private Map<String, Object> filterWritable(Map<String, Object> data, AvueTableMetaService.TableMeta meta) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (data == null || data.isEmpty()) {
            return values;
        }
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.startsWith("_")) {
                continue;
            }
            FrmFieldMetaPO field = meta.getByField(key);
            if (field == null) {
                field = meta.getByColumn(key);
            }
            if (field == null) {
                continue;
            }
            Object value = entry.getValue();
            if (value == null) {
                values.put(field.getDbColumn(), null);
                continue;
            }
            values.put(field.getDbColumn(), convertWrite(value, field));
        }
        return values;
    }

    /**
     * 写侧转换：对齐 DDL 引擎的既有约定——布尔落 SMALLINT 为 1/0，对象落 JSONB 为 JSON 文本
     */
    private Object convertWrite(Object value, FrmFieldMetaPO field) {
        String dbType = field.getDbType() == null ? "" : field.getDbType().toUpperCase(Locale.ROOT);
        if ("SMALLINT".equals(dbType) && value instanceof Boolean bool) {
            return bool ? (short) 1 : (short) 0;
        }
        if ("JSONB".equals(dbType) && !(value instanceof String)) {
            try {
                return objectMapper.writeValueAsString(value);
            } catch (Exception e) {
                throw new ServiceException("字段 " + field.getFieldName() + " 序列化失败");
            }
        }
        return value;
    }

    /**
     * 按列类型给占位符加显式转换，避免 PG 拒绝 String → jsonb/timestamp 的隐式转换
     */
    private String castPlaceholder(FrmFieldMetaPO field) {
        if (field == null || field.getDbType() == null) {
            return "?";
        }
        return switch (field.getDbType().toUpperCase(Locale.ROOT)) {
            case "JSONB" -> "?::jsonb";
            case "TIMESTAMP" -> "?::timestamp";
            case "DATE" -> "?::date";
            case "BIGINT" -> "?::bigint";
            case "NUMERIC" -> "?::numeric";
            case "SMALLINT" -> "?::smallint";
            case "INT" -> "?::int";
            default -> "?";
        };
    }

    /**
     * 行为 C 下把流程侧的状态合并进本页记录（只读，不回写）
     */
    private void mergeInstanceColumns(Target target, List<Map<String, Object>> records) {
        List<String> columns = readInstanceColumns(target.binding);
        if (records.isEmpty() || columns.isEmpty()) {
            return;
        }
        List<String> instIds = new ArrayList<>(records.size());
        for (Map<String, Object> record : records) {
            Object instId = record.get("inst_id");
            if (instId != null) {
                instIds.add(instId.toString());
            }
        }
        Map<String, AvueInstanceColumnService.InstanceState> states = instanceColumnService.batchQuery(instIds);
        if (states.isEmpty()) {
            return;
        }
        for (Map<String, Object> record : records) {
            Object instId = record.get("inst_id");
            AvueInstanceColumnService.InstanceState state =
                    instId == null ? null : states.get(instId.toString());
            if (state == null) {
                continue;
            }
            if (columns.contains("data_status") || columns.contains("business_status")) {
                record.put("data_status", state.getStatus());
                record.put("business_status", state.getStatus());
            }
            if (columns.contains("step_id")) {
                record.put("step_id", state.getCurrentStepName());
            }
            if (columns.contains("current_handler")) {
                record.put("current_handler", state.getCurrentHandler());
            }
        }
    }

    private List<String> readInstanceColumns(FeAvueBinding binding) {
        String json = binding.getInstanceColumns();
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("[AvueData] 实例列解析失败: {}", json);
            return List.of();
        }
    }

    private AvueSubmitHook findHook(String behavior) {
        for (AvueSubmitHook hook : submitHooks) {
            if (hook.supports(behavior)) {
                return hook;
            }
        }
        throw new ServiceException("新建行为 " + behavior + " 尚未接线");
    }

    private String readTitle(Map<String, Object> data) {
        Object title = data.get("_title");
        return title == null ? null : title.toString();
    }

    @SuppressWarnings("unchecked")
    private List<String> readUsers(Object value) {
        if (value instanceof List<?> list) {
            List<String> users = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item != null) {
                    users.add(item.toString());
                }
            }
            return users;
        }
        return List.of();
    }

    private long parseRowId(String rowId) {
        if (StringUtils.isBlank(rowId)) {
            throw new ServiceException("数据ID不能为空");
        }
        try {
            return Long.parseLong(rowId.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("数据ID格式错误");
        }
    }

    private boolean isNumeric(String text) {
        try {
            new BigDecimal(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** LIKE 字面量转义：先转义反斜杠，再转义 % 与 _，与 SQL 的 ESCAPE '\' 配套 */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 一次请求内解析出的绑定与表元信息
     */
    private static class Target {

        private final FeAvueBinding binding;
        private final AvueTableMetaService.TableMeta meta;

        Target(FeAvueBinding binding, AvueTableMetaService.TableMeta meta) {
            this.binding = binding;
            this.meta = meta;
        }
    }
}
