package org.flowengine.avue.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.formula.FormulaColumn;
import org.flowengine.avue.application.formula.FormulaFieldCalculator;
import org.flowengine.avue.application.summary.SummaryAggregator;
import org.flowengine.avue.application.summary.SummaryColumn;
import org.flowengine.avue.application.support.AvueInstanceColumnService;
import org.flowengine.avue.application.support.AvueSubmitContext;
import org.flowengine.avue.application.support.AvueSubmitHook;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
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
    /** G4：公式/汇总运行时配置（option_json 扩展位） */
    private final FormulaConfigService formulaConfigService;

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
        // G4：公式列回显计算（物化与否一律重算，保证页面值与表达式一致）
        FormulaConfigService.RuntimeConfig runtime = formulaConfigService.resolve(configId);
        Map<String, String> formulas = toFormulas(runtime.formulas());
        for (Map<String, Object> row : rows) {
            Map<String, Object> record = toPropRow(row, target.meta);
            applyFormulaRow(record, formulas);
            records.add(record);
        }
        mergeInstanceColumns(target, records);

        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("records", records);
        result.put("total", total);
        if (!runtime.summaries().isEmpty()) {
            result.put("summary", buildSummary(target, runtime, where.toString(), args, records));
        }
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
        // E2：与 page 同口径的范围过滤——知道他人行 ID 也读不到（20261004-chenweihua）
        StringBuilder where = new StringBuilder(" WHERE id = ? AND del_flag = 0 ");
        List<Object> args = new ArrayList<>(List.of((Object) id));
        appendRowScope(target.binding, where, args);
        String sql = "SELECT " + columnSql + " FROM " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + where + " LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, args.toArray());
        if (rows.isEmpty()) {
            throw new ServiceException("数据不存在或已被删除");
        }
        // G4：单行回显同样补公式列计算值（编辑表单里公式字段显示正确值）
        FormulaConfigService.RuntimeConfig runtime = formulaConfigService.resolve(configId);
        Map<String, Object> record = toPropRow(rows.get(0), target.meta);
        applyFormulaRow(record, toFormulas(runtime.formulas()));
        return record;
    }

    /**
     * 新增一行，并按绑定行为分发（crud 直存 / freeflow、process 交给钩子）
     *
     * @return {rowId, instId}
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> add(String configId, Map<String, Object> data) {
        Target target = resolveTarget(configId);
        // G4：新增整行提交，物化列按表达式直接计算覆写（非物化公式列剔除不落库）
        applyFormulaWrites(formulaConfigService.resolve(configId), data, false);
        Map<String, Object> values = filterWritable(data, target.meta);
        String instId = UUID.randomUUID().toString();
        long rowId = insertRow(target, values, instId);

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
     * Excel 批量导入：仅 crud 直存行为放行（freeflow/process 有流程语义，不能绕过）；
     * 每行复用新增的写通道（同白名单 + 同系统列回填），整批单个事务，任一行不可写即整批回滚。
     *
     * @return {total, success}
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importRows(String configId, List<Map<String, Object>> rows) {
        Target target = resolveTarget(configId);
        if (!"crud".equals(target.binding.getAddBehavior())) {
            throw new ServiceException("该表格绑定的是 " + target.binding.getAddBehavior() + " 行为，不支持批量导入");
        }
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入数据不能为空");
        }
        FormulaConfigService.RuntimeConfig runtime = formulaConfigService.resolve(configId);
        // 按「列形状」分组：同形状的行（同列集）合并为一次 batchUpdate，
        // 批量导入从 N 次单条往返降到「形状数」次批量往返（典型单形状 = 1 次）
        Map<String, InsertPlan> plans = new LinkedHashMap<>();
        Map<String, List<Object[]>> argsByShape = new LinkedHashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            // G4：导入等同新增，物化列逐行按表达式计算
            applyFormulaWrites(runtime, rows.get(i), false);
            Map<String, Object> values = filterWritable(rows.get(i), target.meta);
            if (values.isEmpty()) {
                throw new ServiceException("第 " + (i + 1) + " 行没有可写入的业务字段");
            }
            InsertPlan plan = buildInsertPlan(target, values, UUID.randomUUID().toString());
            plans.put(plan.shapeKey(), plan);
            argsByShape.computeIfAbsent(plan.shapeKey(), k -> new ArrayList<>()).add(plan.args().toArray());
        }
        // 全部行通过校验后才执行写入：任一行不可写在构造阶段已抛错，
        // @Transactional 兜底整批回滚，杜绝「前几行已插、后几行抛错」的脏半批
        for (InsertPlan plan : plans.values()) {
            jdbcTemplate.batchUpdate(buildInsertSql(target, plan), argsByShape.get(plan.shapeKey()));
        }
        Map<String, Object> result = new LinkedHashMap<>(2);
        result.put("total", rows.size());
        result.put("success", rows.size());
        return result;
    }

    /**
     * 插入一行并回填系统列（inst_id / form_key / create_by / create_time 等），返回生成的行 id。
     * add 与批量导入共用 buildInsertPlan 构造同一份列序与参数，保证两条链路行为一致。
     */
    private long insertRow(Target target, Map<String, Object> values, String instId) {
        InsertPlan plan = buildInsertPlan(target, values, instId);
        Long rowId = jdbcTemplate.queryForObject(buildInsertSql(target, plan) + " RETURNING id",
                Long.class, plan.args().toArray());
        if (rowId == null) {
            throw new ServiceException("新增失败");
        }
        return rowId;
    }

    /** INSERT 计划：白名单业务列 + 系统列的列序 / 占位符 / 参数（add 与导入共用同一构造） */
    private InsertPlan buildInsertPlan(Target target, Map<String, Object> values, String instId) {
        String userId = LoginHelper.getUserIdStr();
        Long deptId = LoginHelper.getDeptId();
        LocalDateTime now = LocalDateTime.now();

        List<String> columns = new ArrayList<>(values.keySet());
        Collections.addAll(columns, "inst_id", "form_key", "form_version", "starter", "dept_id",
                "create_by", "create_time", "update_time", "del_flag");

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
        // 20261129 P0-4：与 appendRowScope 同口径落库租户值，避免写入后自己读不到。
        // values 来自字段白名单，正常不含 tenant_id；这里再防一次重名列。
        if (!columns.contains("tenant_id")) {
            columns.add("tenant_id");
            args.add(TenantHelper.getTenantIdOrDefault());
            placeholders.add("?::varchar");
        }
        return new InsertPlan(columns, placeholders, args);
    }

    /** INSERT SQL 组装：列与占位符均来自 InsertPlan，列名 quoteIdent 防注入并保留大小写 */
    private String buildInsertSql(Target target, InsertPlan plan) {
        String columnSql = String.join(", ", plan.columns().stream()
                .map(FormTableManagerService::quoteIdent).toArray(String[]::new));
        return "INSERT INTO " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " (" + columnSql + ") VALUES (" + String.join(", ", plan.placeholders()) + ")";
    }

    /** 单行 INSERT 计划；shapeKey 相同即 SQL 完全一致，可合并为一次 batchUpdate */
    private record InsertPlan(List<String> columns, List<String> placeholders, List<Object> args) {
        String shapeKey() {
            return String.join("|", columns);
        }
    }

    /**
     * 修改一行（只更新字段白名单内的列）
     */
    @Transactional(rollbackFor = Exception.class)
    public void edit(String configId, String rowId, Map<String, Object> data) {
        Target target = resolveTarget(configId);
        long id = parseRowId(rowId);
        // G4：编辑按「提交是否携带公式列」决定是否重算（局部更新不动物化值）
        applyFormulaWrites(formulaConfigService.resolve(configId), data, true);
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
        // E2：范围谓词并进 UPDATE 的 WHERE，越权行命中 0 行、与"不存在"同口径报错（20261004-chenweihua）
        StringBuilder where = new StringBuilder(" WHERE id = ? AND del_flag = 0 ");
        appendRowScope(target.binding, where, args);
        String sql = "UPDATE " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " SET " + String.join(", ", sets) + where;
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
        StringBuilder where = new StringBuilder(" WHERE id IN (" + placeholders + ") AND del_flag = 0 ");
        List<Object> args = new ArrayList<>();
        args.add(LocalDateTime.now());
        args.addAll(ids);
        // E2：范围谓词收口——批量删同样只删自己有权看到的行（20261004-chenweihua）
        appendRowScope(target.binding, where, args);
        String sql = "UPDATE " + FormTableManagerService.quoteIdent(target.meta.getTableName())
                + " SET del_flag = 1, update_time = ?::timestamp" + where;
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
        // 20261129 P0-4：row_scope=all 只表示「同租户内不过滤创建人/部门」，绝不等于跨租户放行。
        // fe_frm_* 动态表豁免 MP 租户拦截器，这里是无条件的第一道租户谓词，
        // page/get/update/delete/汇总共用一个收口点，避免逐个方法遗漏。
        where.append(" AND tenant_id = ? ");
        args.add(TenantHelper.getTenantIdOrDefault());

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

    // ===================== G4 公式 / 汇总 =====================

    /**
     * 写链路公式处理（新增/编辑/导入共用）：
     * 1) materialized=false 的公式列：从提交数据剔除。运行时计算值不落库为原则，
     *    即使前端把回显值带回来也不能写进物理列；
     * 2) materialized=true 的物化列：新增/导入整行提交 → 按表达式重算覆写；
     *    编辑且提交数据未携带该列（局部更新）→ 跳过计算，保留库里原值，
     *    避免「只改名称」这类局部提交把金额误算成空。
     */
    private void applyFormulaWrites(FormulaConfigService.RuntimeConfig runtime,
                                    Map<String, Object> data, boolean partialEdit) {
        if (data == null || runtime == null || runtime.formulas().isEmpty()) {
            return;
        }
        Map<String, String> materialized = new LinkedHashMap<>();
        for (FormulaColumn column : runtime.formulas()) {
            if (column.materialized()) {
                if (partialEdit && !data.containsKey(column.prop())) {
                    continue; // 本次没带该列，视为不动它
                }
                materialized.put(column.prop(), column.expression());
            } else {
                data.remove(column.prop());
            }
        }
        if (!materialized.isEmpty()) {
            FormulaFieldCalculator.calculate(data, materialized);
            if (partialEdit) {
                // 局部更新：重算结果为空（依赖列未随本次提交带全，如只改名称）→ 撤回该列，
                // 让 filterWritable 不写它，保住库内原值（与「未携带公式列不重算」同一目标）
                for (String prop : materialized.keySet()) {
                    if (data.get(prop) == null) {
                        data.remove(prop);
                    }
                }
            }
        }
    }

    /**
     * 公式列 → 表达式映射（回显/写回共用同一份）
     */
    private static Map<String, String> toFormulas(List<FormulaColumn> columns) {
        Map<String, String> formulas = new LinkedHashMap<>(columns.size());
        for (FormulaColumn column : columns) {
            formulas.put(column.prop(), column.expression());
        }
        return formulas;
    }

    /**
     * 单行公式回显计算：任一表达式求值失败（除零、脏数据等）只把该行公式列置空并告警，
     * 绝不让单行数据问题拖垮整个列表/详情接口——公式错误是数据问题，不是服务故障。
     */
    private void applyFormulaRow(Map<String, Object> record, Map<String, String> formulas) {
        if (formulas.isEmpty()) {
            return;
        }
        try {
            FormulaFieldCalculator.calculate(record, formulas);
        } catch (Exception e) {
            for (String prop : formulas.keySet()) {
                record.put(prop, null);
            }
            log.warn("[AvueData] 公式计算失败，该行公式列置空: {}", e.getMessage());
        }
    }

    /**
     * 构造列汇总：
     * 1) 物理列：一条 SQL 全量聚合（复用列表的 where：行级权限 + 搜索条件），
     *    合计随筛选变化，是全量口径；
     * 2) 公式列：SQL 无法对运行时表达式求值，退化为当前页内存聚合（SummaryAggregator）。
     *    两种口径语义上不等价，公式列合计代表「当前页可见行」，注释明示。
     *
     * @return prop → 聚合值（BigDecimal / Long / null）；无该列的物理列或公式列时跳过
     */
    private Map<String, Object> buildSummary(Target target, FormulaConfigService.RuntimeConfig runtime,
                                             String whereSql, List<Object> whereArgs,
                                             List<Map<String, Object>> records) {
        Map<String, Object> summary = new LinkedHashMap<>();

        // 1) 物理列：全量 SQL 聚合，一次查询返回所有聚合结果
        List<String[]> aggColumns = new ArrayList<>();
        int seq = 0;
        for (SummaryColumn sc : runtime.summaries()) {
            FrmFieldMetaPO field = target.meta.getByField(sc.prop());
            if (field == null || field.getDbColumn() == null) {
                continue; // 纯公式列 / 非物理列：走内存聚合
            }
            aggColumns.add(new String[]{
                    sc.prop(),
                    sc.func().toUpperCase(Locale.ROOT) + "("
                            + FormTableManagerService.quoteIdent(field.getDbColumn()) + ") AS \"s" + seq + "\""});
            seq++;
        }
        if (!aggColumns.isEmpty()) {
            String aggSql = "SELECT " + aggColumns.stream().map(a -> a[1])
                    .collect(java.util.stream.Collectors.joining(", "))
                    + " FROM " + FormTableManagerService.quoteIdent(target.meta.getTableName()) + whereSql;
            Map<String, Object> aggRow = jdbcTemplate.queryForMap(aggSql, whereArgs.toArray());
            for (int i = 0; i < aggColumns.size(); i++) {
                summary.put(aggColumns.get(i)[0], aggRow.get("s" + i));
            }
        }

        // 2) 公式列：本页内存聚合（当前页口径）
        for (SummaryColumn sc : runtime.summaries()) {
            if (summary.containsKey(sc.prop())) {
                continue;
            }
            List<Object> values = new ArrayList<>(records.size());
            for (Map<String, Object> record : records) {
                values.add(record.get(sc.prop()));
            }
            summary.put(sc.prop(), SummaryAggregator.aggregate(sc.func(), values));
        }
        return summary;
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
