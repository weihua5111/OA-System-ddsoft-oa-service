package org.flowengine.database.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.domain.dto.RowUpdateDTO;
import org.flowengine.database.domain.dto.SqlPreviewDTO;
import org.flowengine.database.domain.entity.DataAuditLog;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.security.DynamicTableGuard;
import org.flowengine.database.security.IdentifierValidator;
import org.flowengine.database.security.RowSqlBuilder;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.database.service.ITableDataService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261013-chenweihua: 表数据行编辑服务实现（B2）。
 *
 * <h2>本类的七步流程（对应清单 F3.1，逐步落地）</h2>
 * <ol>
 *   <li>校验表名（{@link IdentifierValidator}）</li>
 *   <li>校验列名白名单 + <b>列确实存在</b>（查 information_schema，不靠猜）</li>
 *   <li>校验 PK 列存在，且<b>不在被更新的列里</b>（不能改主键）</li>
 *   <li>校验类型：JSONB 列校验 JSON 合法性；数值列校验可解析</li>
 *   <li>生成 {@code UPDATE … WHERE pk = ? RETURNING *}（{@link RowSqlBuilder}）</li>
 *   <li>执行 + 写审计日志（<b>记前后值</b>）</li>
 *   <li>返回更新后的整行</li>
 * </ol>
 *
 * <h2>🔴 动态表：数据操作放行，结构操作由 {@link DynamicTableGuard} 负责</h2>
 * <p>本类只做<b>行级 DML</b>，对 {@code fe_frm_*} 表完全开放 ——
 * 在数据表格里编辑表单数据是本模块的核心用途。
 * 结构保护在 {@code TableObjectServiceImpl} 与 {@code SqlEditorServiceImpl} 里，
 * 三者职责不重叠。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
public class TableDataServiceImpl implements ITableDataService {

    private final IDatabaseConnService databaseConnService;
    private final DynamicDataSourceRegistry dataSourceRegistry;
    private final DatabasePasswordEncryptor passwordEncryptor;
    private final DynamicTableGuard dynamicTableGuard;

    /**
     * 🔴 20261013-chenweihua: 审计专用 JdbcTemplate（走<b>主库</b>，不是被操作的业务连接）。
     *
     * <p>用 Spring 容器里的默认数据源注入。理由：批量更新失败时整批要回滚，
     * 若审计与业务在同一个事务里，回滚会把审计记录一起抹掉 ——
     * 而「谁试图改了什么但没改成」恰恰是最需要留痕的信息。</p>
     *
     * <p>⚠️ 这里<b>手写构造器</b>而不用 {@code @RequiredArgsConstructor}：
     * Lombok 生成构造器时<b>不会复制</b>字段上的 {@code @Qualifier}，
     * 结果是注入到别的 JdbcTemplate（主库的动态数据源），
     * 审计会写到错误的库 —— 这类错误不会报错，只会让审计「静默失效」。
     * {@code @RequiredArgsConstructor} 保留在类上时也需要 {@code @ConstructorProperties}，
     * 因此显式声明更可靠。</p>
     */
    private final JdbcTemplate auditJdbcTemplate;

    public TableDataServiceImpl(IDatabaseConnService databaseConnService,
                                DynamicDataSourceRegistry dataSourceRegistry,
                                DatabasePasswordEncryptor passwordEncryptor,
                                DynamicTableGuard dynamicTableGuard,
                                @org.springframework.beans.factory.annotation.Qualifier("auditJdbcTemplate")
                                JdbcTemplate auditJdbcTemplate) {
        this.databaseConnService = databaseConnService;
        this.dataSourceRegistry = dataSourceRegistry;
        this.passwordEncryptor = passwordEncryptor;
        this.dynamicTableGuard = dynamicTableGuard;
        this.auditJdbcTemplate = auditJdbcTemplate;
    }

    private static final String DEFAULT_SCHEMA = "public";

    /** JSONB 归一化类型名 */
    private static final String JSONB = "jsonb";

    // ==================== 单行更新 ====================

    @Override
    public Map<String, Object> updateRow(Long connectionId, String table, RowUpdateDTO dto,
                                         Long userId, String operator, String ipAddress) {
        String tbl = IdentifierValidator.validateExisting(table, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        // ① 表名已校验
        // ②③④ 校验列存在性 / PK 合法性 / 类型合法性
        Map<String, String> columnTypes = resolveColumns(jdbc, schema, tbl,
                dto.getRow() == null ? Map.of() : dto.getRow(),
                dto.getPkColumns() == null ? Map.of() : dto.getPkColumns());
        // 20261014-chenweihua: 这里必须传「被更新的列」= row 的 key。
        // 🔴 原来传的是 resolveColumns 的合并结果（业务列 + 主键列），
        //    于是「主键出现在被更新列里」这条判断**恒为真**，
        //    只要按契约传 pkColumns（它是 WHERE 条件，必传）就必然抛「不允许修改主键列」
        //    ⇒ 行更新 100% 失败，且报错信息把用户指向「你在改主键」，方向完全错了。
        assertPkNotInUpdateColumns(dto,
                dto.getRow() == null ? List.of() : new ArrayList<>(dto.getRow().keySet()));

        // 读取改前值（审计必需，且用于乐观锁检测）
        Map<String, Object> before = selectRowByPk(jdbc, schema, tbl, dto.getPkColumns());

        if (before == null) {
            throw new ServiceException("要更新的行不存在（主键 "
                    + RowSqlBuilder.describeRow(dto.getPkColumns()) + "）");
        }

        // 乐观锁：调用方带 expectedRow 时，检测并发冲突
        assertNoConcurrentModification(before, dto.getExpectedRow(), tbl);

        // ⑤ 生成 SQL（与预览接口共用 RowSqlBuilder，保证两边完全一致）
        List<String> setColumns = new ArrayList<>();
        List<Object> setValues = new ArrayList<>();
        RowSqlBuilder.split(dto.getRow(), setColumns, setValues);
        setValues = coerceValues(setValues, setColumns, columnTypes, tbl);

        List<String> pkCols = new ArrayList<>();
        List<Object> pkVals = new ArrayList<>();
        RowSqlBuilder.split(dto.getPkColumns(), pkCols, pkVals);

        String quotedTable = qualified(schema, tbl);
        String sql = RowSqlBuilder.buildUpdateSql(quotedTable, setColumns, setValues, pkCols, pkVals);

        // ⑥ 执行 + 审计
        List<Object> allParams = new ArrayList<>(setValues);
        allParams.addAll(pkVals);
        Map<String, Object> after;
        try {
            after = jdbc.queryForMap(sql, allParams.toArray());
        } catch (Exception e) {
            writeAudit(DataAuditLog.failure(connectionId, tbl, "UPDATE",
                    RowSqlBuilder.describeRow(dto.getPkColumns()), sql, userId, operator, ipAddress,
                    e.getMessage()));
            throw new ServiceException("更新失败: " + rootMessage(e), e);
        }

        if (after == null || after.isEmpty()) {
            writeAudit(DataAuditLog.failure(connectionId, tbl, "UPDATE",
                    RowSqlBuilder.describeRow(dto.getPkColumns()), sql, userId, operator, ipAddress,
                    "未影响任何行"));
            throw new ServiceException("更新未命中任何行，请检查主键值是否正确");
        }

        // 🔴 审计必须同时记改前值与改后值，否则误改后无法追溯与回滚
        writeAudit(DataAuditLog.success(connectionId, tbl, "UPDATE",
                RowSqlBuilder.describeRow(dto.getPkColumns()),
                RowSqlBuilder.describeRow(before),
                RowSqlBuilder.describeRow(after),
                sql, userId, operator, ipAddress));

        // ⑦ 返回更新后的整行
        return after;
    }

    // ==================== 单行删除 ====================

    @Override
    public int deleteRow(Long connectionId, String table, RowUpdateDTO dto,
                         Long userId, String operator, String ipAddress) {
        String tbl = IdentifierValidator.validateExisting(table, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        // F6.5：危险操作后端强制确认
        if (!Boolean.TRUE.equals(dto.getConfirm())) {
            throw new ServiceException("危险操作（删行）：请显式传 confirm=true 确认。"
                    + "前端弹窗可以被绕过（直接调接口），所以服务端必须再卡一道。");
        }

        // 校验 PK 列存在
        resolveColumns(jdbc, schema, tbl, Map.of(),
                dto.getPkColumns() == null ? Map.of() : dto.getPkColumns());

        Map<String, Object> before = selectRowByPk(jdbc, schema, tbl, dto.getPkColumns());
        if (before == null) {
            throw new ServiceException("要删除的行不存在");
        }

        List<String> pkCols = new ArrayList<>();
        List<Object> pkVals = new ArrayList<>();
        RowSqlBuilder.split(dto.getPkColumns(), pkCols, pkVals);

        String sql = RowSqlBuilder.buildDeleteSql(qualified(schema, tbl), pkCols, pkVals);

        int affected;
        try {
            affected = jdbc.update(sql, pkVals.toArray());
        } catch (Exception e) {
            writeAudit(DataAuditLog.failure(connectionId, tbl, "DELETE",
                    RowSqlBuilder.describeRow(dto.getPkColumns()), sql, userId, operator, ipAddress,
                    e.getMessage()));
            throw new ServiceException("删除失败: " + rootMessage(e), e);
        }

        // 🔴 删行必须记改前值 —— 行没了之后就再也取不回来了
        writeAudit(DataAuditLog.success(connectionId, tbl, "DELETE",
                RowSqlBuilder.describeRow(dto.getPkColumns()),
                RowSqlBuilder.describeRow(before),
                null, sql, userId, operator, ipAddress));

        return affected;
    }

    // ==================== 单行插入 ====================

    @Override
    public Map<String, Object> insertRow(Long connectionId, String table, RowUpdateDTO dto,
                                         Long userId, String operator, String ipAddress) {
        String tbl = IdentifierValidator.validateExisting(table, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        if (dto.getRow() == null || dto.getRow().isEmpty()) {
            throw new ServiceException("没有要插入的列");
        }

        Map<String, String> columnTypes = resolveColumns(jdbc, schema, tbl, dto.getRow(), Map.of());

        List<String> columns = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        RowSqlBuilder.split(dto.getRow(), columns, values);
        values = coerceValues(values, columns, columnTypes, tbl);

        String sql = RowSqlBuilder.buildInsertSql(qualified(schema, tbl), columns, values);

        Map<String, Object> after;
        try {
            after = jdbc.queryForMap(sql, values.toArray());
        } catch (Exception e) {
            writeAudit(DataAuditLog.failure(connectionId, tbl, "INSERT", null, sql,
                    userId, operator, ipAddress, e.getMessage()));
            throw new ServiceException("插入失败: " + rootMessage(e), e);
        }

        writeAudit(DataAuditLog.success(connectionId, tbl, "INSERT", null, null,
                RowSqlBuilder.describeRow(after), sql, userId, operator, ipAddress));
        return after;
    }

    // ==================== 预览（不执行）====================

    @Override
    public SqlPreviewDTO previewUpdate(Long connectionId, String table, RowUpdateDTO dto) {
        return buildPreview(connectionId, table, dto, "UPDATE");
    }

    @Override
    public SqlPreviewDTO previewDelete(Long connectionId, String table, RowUpdateDTO dto) {
        return buildPreview(connectionId, table, dto, "DELETE");
    }

    @Override
    public SqlPreviewDTO previewInsert(Long connectionId, String table, RowUpdateDTO dto) {
        return buildPreview(connectionId, table, dto, "INSERT");
    }

    /**
     * 20261013-chenweihua: 三种预览走同一条构建路径。
     *
     * <p>🔴 <b>这是验收项 A8 的核心</b>：预览与执行必须调用<b>同一个</b>
     * {@link RowSqlBuilder} 方法。分开写两份拼串逻辑，迟早会不一致，
     * 而不一致的预览比没有预览更危险 —— 用户会基于错误的认知点「应用」。</p>
     */
    private SqlPreviewDTO buildPreview(Long connectionId, String table, RowUpdateDTO dto, String op) {
        String tbl = IdentifierValidator.validateExisting(table, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        String quotedTable = qualified(schema, tbl);

        List<Object> params = new ArrayList<>();
        String sql;
        List<String> warnings = new ArrayList<>();

        switch (op) {
            case "UPDATE" -> {
                Map<String, String> types = resolveColumns(jdbc, schema, tbl,
                        dto.getRow() == null ? Map.of() : dto.getRow(),
                        dto.getPkColumns() == null ? Map.of() : dto.getPkColumns());
                // 同 updateRow：只把 row 的 key 当作「被更新的列」，不能带 pkColumns
                assertPkNotInUpdateColumns(dto,
                        dto.getRow() == null ? List.of() : new ArrayList<>(dto.getRow().keySet()));
                List<String> setCols = new ArrayList<>();
                List<Object> setVals = new ArrayList<>();
                RowSqlBuilder.split(dto.getRow(), setCols, setVals);
                List<String> pkCols = new ArrayList<>();
                List<Object> pkVals = new ArrayList<>();
                RowSqlBuilder.split(dto.getPkColumns(), pkCols, pkVals);
                sql = RowSqlBuilder.buildUpdateSql(quotedTable, setCols, setVals, pkCols, pkVals);
                params.addAll(setVals);
                params.addAll(pkVals);
                // 能预判的影响行数
                Integer matches = countByPk(jdbc, schema, tbl, dto.getPkColumns());
                if (matches != null) {
                    warnings.add("该操作将影响 " + matches + " 行");
                }
                warnings.add("SQL 中的 ? 为参数占位符，真实值以参数绑定方式传入，不出现在 SQL 文本里");
            }
            case "DELETE" -> {
                resolveColumns(jdbc, schema, tbl, Map.of(),
                        dto.getPkColumns() == null ? Map.of() : dto.getPkColumns());
                List<String> pkCols = new ArrayList<>();
                List<Object> pkVals = new ArrayList<>();
                RowSqlBuilder.split(dto.getPkColumns(), pkCols, pkVals);
                sql = RowSqlBuilder.buildDeleteSql(quotedTable, pkCols, pkVals);
                params.addAll(pkVals);
                Integer matches = countByPk(jdbc, schema, tbl, dto.getPkColumns());
                if (matches != null) {
                    warnings.add("该操作将永久删除 " + matches + " 行，且不可恢复");
                }
            }
            case "INSERT" -> {
                Map<String, String> types = resolveColumns(jdbc, schema, tbl, dto.getRow(), Map.of());
                List<String> cols = new ArrayList<>();
                List<Object> vals = new ArrayList<>();
                RowSqlBuilder.split(dto.getRow(), cols, vals);
                sql = RowSqlBuilder.buildInsertSql(quotedTable, cols, vals);
                params.addAll(vals);
                warnings.add("将插入 1 行");
            }
            default -> throw new ServiceException("不支持的预览操作: " + op);
        }

        SqlPreviewDTO preview = new SqlPreviewDTO();
        preview.setTableName(tbl);
        preview.setOperation(op);
        preview.setSql(sql);
        preview.setParams(params);
        preview.setWarnings(warnings);
        preview.setEstimatedRows("UPDATE".equals(op) || "DELETE".equals(op)
                ? countByPk(jdbc, schema, tbl, dto.getPkColumns()) : 1);
        return preview;
    }

    // ==================== 批量更新 ====================

    @Override
    public Map<String, Object> batchUpdate(Long connectionId, String table, List<RowUpdateDTO> updates,
                                           Long userId, String operator, String ipAddress) {
        if (updates == null || updates.isEmpty()) {
            throw new ServiceException("批量更新没有待提交的改动");
        }
        // 🔴 20261014-chenweihua（清单 F3.3 / 验收 A9）：这里是**真数据库事务**，不是口头保证。
        //
        // 此前实现只逐行调 updateRow（各自 autoCommit），失败时却在给用户的报错里写
        // 「本次批量更新已全部回滚（前面成功的 N 行不会生效）」—— 实测第 1 行**已经落库**，
        // 即接口在**凭空声称回滚**。这比「部分成功」更危险：用户以为整批没存进去，实际存了一半。
        //
        // 现在用 TransactionTemplate 把整批包进一个事务：JdbcTemplate 取连接走
        // DataSourceUtils.getConnection，事务期间返回的是**同一个被绑定的连接** ⇒ 任一行失败即整批回滚。
        // ⚠️ 事务键必须是同一个 DataSource 实例（见 resolveDataSource 的说明），
        //    所以这里不能用 jdbcTemplate(connectionId) 里临时 new 的那个。
        String tbl = IdentifierValidator.validate(table, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);

        TransactionTemplate txTemplate = new TransactionTemplate(
                new DataSourceTransactionManager(resolveDataSource(connectionId)));

        List<String> details = new ArrayList<>();
        List<Map<String, Object>> appliedRows = new ArrayList<>();
        int[] successCount = {0};

        try {
            txTemplate.executeWithoutResult(status -> {
                for (int i = 0; i < updates.size(); i++) {
                    RowUpdateDTO u = updates.get(i);
                    Map<String, Object> row;
                    try {
                        row = updateRow(connectionId, tbl, u, userId, operator, ipAddress);
                    } catch (Exception e) {
                        details.add("第 " + (i + 1) + " 行失败: " + e.getMessage());
                        // 抛出 ⇒ TransactionTemplate 回滚整批（真的回滚）
                        throw new ServiceException("批量更新第 " + (i + 1) + " 行失败: " + e.getMessage()
                                + "。本次批量更新已由数据库事务整批回滚，前面成功的 "
                                + successCount[0] + " 行已撤销。");
                    }
                    appliedRows.add(row);
                    successCount[0]++;
                    details.add("第 " + (i + 1) + " 行成功");
                }
            });
        } catch (Exception e) {
            log.warn("[TableData] 批量更新整批回滚: table={}, total={}, applied={}, cause={}",
                    tbl, updates.size(), successCount[0], e.getMessage());
            if (e instanceof ServiceException se) {
                throw se;
            }
            throw new ServiceException("批量更新失败，已整批回滚（" + successCount[0] + " 行改动已撤销）: "
                    + e.getMessage());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("total", updates.size());
        result.put("succeeded", successCount[0]);
        result.put("rolledBack", false);
        result.put("details", details);
        return result;
    }

    // ==================== 校验辅助 ====================

    /**
     * 20261013-chenweihua: 解析并校验所有涉及列，返回 {@code 列名 → 归一化类型}。
     *
     * <p>🔴 列必须<b>实际存在</b>，不能只做格式校验 ——
     * 格式合法但表里没有这一列的 UPDATE 会直接被 PG 拒绝，
     * 用户拿到的是「column "xxx" does not exist」这种对运维不友好的英文原文。</p>
     *
     * <p>🔴 类型用 {@code format_type(atttypid, atttypmod)} 取 PG 认定的规范写法，
     * 而不是硬编码类型 OID（varchar=1043 / text=25 / jsonb=3802）——
     * 写错 OID 会报「操作符不存在: character varying = integer」这类极难定位的错误。</p>
     */
    private Map<String, String> resolveColumns(JdbcTemplate jdbc, String schema, String table,
                                               Map<String, Object> dataColumns,
                                               Map<String, Object> pkColumns) {
        Map<String, String> result = new LinkedHashMap<>();
        List<String> allColumns = new ArrayList<>();
        allColumns.addAll(dataColumns.keySet());
        allColumns.addAll(pkColumns.keySet());

        for (String raw : allColumns) {
            String col = IdentifierValidator.validateExisting(raw, "列名");
            String type = currentColumnType(jdbc, schema, table, col);
            if (type == null) {
                throw new ServiceException("表 " + table + " 中不存在列 " + col);
            }
            result.put(col, type);
        }
        return result;
    }

    /** 主键列不能出现在被更新的列里 */
    private void assertPkNotInUpdateColumns(RowUpdateDTO dto, java.util.Collection<String> updateColumns) {
        if (dto.getRow() == null || dto.getPkColumns() == null) {
            return;
        }
        for (String pk : dto.getPkColumns().keySet()) {
            if (updateColumns.contains(pk)) {
                throw new ServiceException("不允许修改主键列 " + pk
                        + "。改主键会让所有引用该行的关联失效，如确需修改请先删除再重新插入。");
            }
        }
    }

    /**
     * 20261013-chenweihua: 乐观锁 —— 检测「我读到的值是否还是当前值」。
     *
     * <p>两个人同时打开同一行编辑时，后保存者会静默覆盖先保存者的改动。
     * 带 {@code expectedRow} 时可检测出这种冲突并明确报错。</p>
     */
    private void assertNoConcurrentModification(Map<String, Object> current,
                                               Map<String, Object> expected, String table) {
        if (expected == null || expected.isEmpty()) {
            return;
        }
        List<String> conflicts = new ArrayList<>();
        for (Map.Entry<String, Object> e : expected.entrySet()) {
            String col = e.getKey();
            Object expectedValue = e.getValue();
            if (!current.containsKey(col)) {
                continue;
            }
            Object currentValue = current.get(col);
            if (!valuesEqual(expectedValue, currentValue)) {
                conflicts.add(col);
            }
        }
        if (!conflicts.isEmpty()) {
            throw new ServiceException("数据已被他人修改（冲突列: " + String.join(", ", conflicts)
                    + "）。请刷新后重新编辑，以免覆盖别人的改动。");
        }
    }

    /**
     * 值比较。
     *
     * <p>⚠️ 必须区分 {@code null} 与字符串 {@code "null"}：
     * 用 {@code String.valueOf} 比较会让两者相等，
     * 于是「把值改成 null」这种改动会被乐观锁误判成「没有变化」而放过。</p>
     */
    private boolean valuesEqual(Object a, Object b) {
        if (a == null || b == null) {
            return a == b;
        }
        if (a instanceof Number && b instanceof Number) {
            return ((Number) a).doubleValue() == ((Number) b).doubleValue();
        }
        return String.valueOf(a).equals(String.valueOf(b));
    }

    /**
     * 20261013-chenweihua: 按列真实类型转换值。
     *
     * <p>主要是 JSONB 列：前端传来的通常是 JSON 字符串，必须<b>校验合法性</b>，
     * 非法时明确报错而不是让 PG 报晦涩的原文，更不能静默截断。</p>
     */
    private List<Object> coerceValues(List<Object> values, List<String> columns,
                                      Map<String, String> columnTypes, String table) {
        List<Object> result = new ArrayList<>(values.size());
        for (int i = 0; i < values.size(); i++) {
            Object v = values.get(i);
            String type = columnTypes.get(columns.get(i));
            result.add(coerceValue(v, type, table, columns.get(i)));
        }
        return result;
    }

    /**
     * 🔴 单值类型转换：JSONB 必须校验合法性（F3.4）。
     */
    private Object coerceValue(Object value, String normalizedType, String table, String column) {
        if (value == null) {
            return null;
        }
        String type = normalizedType == null ? "" : normalizedType.toLowerCase(Locale.ROOT);
        if (type.startsWith(JSONB) || type.equals("json")) {
            return validateJsonb(value, table, column);
        }
        return value;
    }

    /**
     * 20261013-chenweihua: JSONB 合法性校验。
     *
     * <p><b>🔴 禁止对 JSONB 做字符串截断</b> —— 这是旧映射表踩过的坑：
     * 截断后的 JSON 依然「看起来是字符串」，能存进 varchar，
     * 但业务侧拿到的是一个语法错误的对象，错误会一路传播到渲染层才暴露。</p>
     *
     * <p>校验用 Jackson 3（Spring Boot 4 配套版本）。</p>
     */
    private Object validateJsonb(Object value, String table, String column) {
        if (value instanceof Map || value instanceof List) {
            // 已经是结构化对象，直接序列化成 JSON 文本交给驱动
            try {
                return toJsonbParameter(JSON.writeValueAsString(value), table, column);
            } catch (ServiceException e) {
                throw e;
            } catch (Exception e) {
                throw new ServiceException("表 " + table + " 的列 " + column
                        + " 是 JSONB 类型，序列化失败: " + e.getMessage());
            }
        }
        String text = String.valueOf(value);
        try {
            // 只校验语法，不改变内容 —— 保留用户输入的原始排版
            JSON.readTree(text);
            return toJsonbParameter(text, table, column);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("表 " + table + " 的列 " + column
                    + " 是 JSONB 类型，但提交的内容不是合法 JSON，已拒绝保存。原因: " + e.getMessage()
                    + "。请检查 JSON 语法（注意引号、逗号、括号必须配对）。");
        }
    }

    /**
     * 20261014-chenweihua: 把已校验的 JSON 文本包成<b>驱动可识别为 jsonb 的参数</b>。
     *
     * <p>🔴 不包会怎样：{@code jdbc.update(sql, String)} 走 {@code setString}，
     * PG 收到的是 {@code character varying}，而目标是 jsonb 列
     * ⇒ 报 {@code 42804 字段 "j" 的类型为 jsonb, 但表达式的类型为 character varying}。
     * 这个错误号被 Spring 归入 {@code BadSqlGrammarException}，
     * 于是现象变成「bad SQL grammar [INSERT INTO … VALUES (?, ?)]」——
     * **SQL 语法其实完全正确**，凭这句话找不到病因（与 A5 的 42P10 是同一类翻译陷阱）。</p>
     *
     * <p>用驱动原生的 {@code PGobject} 而不是给占位符加 {@code ::jsonb} 强转：
     * 后者要改 {@code RowSqlBuilder} 的签名把列类型传进去，而这些 SQL 同时用于
     * 执行与预览两条路，改签名会把类型细节泄漏到只做展示的预览里。
     * 本模块已经以编译期依赖引入 PostgreSQL 驱动，用 PGobject 是更小的改动面。</p>
     */
    private Object toJsonbParameter(String jsonText, String table, String column) {
        try {
            org.postgresql.util.PGobject pg = new org.postgresql.util.PGobject();
            pg.setType(JSONB);
            pg.setValue(jsonText);
            return pg;
        } catch (Exception e) {
            throw new ServiceException("表 " + table + " 的列 " + column
                    + " 是 JSONB 类型，参数构造失败: " + e.getMessage());
        }
    }

    /** Jackson 3 实例（Boot 4 配套） */
    private static final tools.jackson.databind.json.JsonMapper JSON =
            tools.jackson.databind.json.JsonMapper.builder().build();

    // ==================== 审计 ====================

    /**
     * 20261013-chenweihua: 写数据编辑审计（F3.5）。
     *
     * <p>⚠️ 审计写入失败<b>不阻断</b>业务操作：审计表写不进去就让用户改不了数据，
     * 是本末倒置。但必须打 ERROR 日志，让「审计失效」这件事本身可被察觉。</p>
     */
    private void writeAudit(DataAuditLog audit) {
        try {
            auditJdbcTemplate.update(
                    "INSERT INTO db_data_audit_log "
                            + "(connection_id, table_name, operation, pk_values, before_value, "
                            + " after_value, sql_text, operator, user_id, ip_address, success, "
                            + " error_message, create_time) "
                            + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,NOW())",
                    audit.getConnectionId(), audit.getTableName(), audit.getOperation(),
                    audit.getPkValues(), audit.getBeforeValue(), audit.getAfterValue(),
                    truncate(audit.getSqlText()), audit.getOperator(), audit.getUserId(),
                    audit.getIpAddress(), audit.getSuccess(), audit.getErrorMessage());
        } catch (Exception e) {
            log.error("🔴 数据编辑审计写入失败（审计失效，数据改动仍已生效）: {} / {}",
                    audit.getTableName(), audit.getOperation(), e);
        }
    }

    /** 审计 SQL 过长时截断，避免超长文本撑爆审计表 */
    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() <= 4000 ? text : text.substring(0, 4000) + "…(已截断)";
    }

    // ==================== 查询辅助 ====================

    /** 拼限定表名（schema 与表名均已过 IdentifierValidator） */
    private String qualified(String schema, String table) {
        return IdentifierValidator.quote(schema) + "." + IdentifierValidator.quote(table);
    }

    private Map<String, Object> selectRowByPk(JdbcTemplate jdbc, String schema, String table,
                                              Map<String, Object> pkColumns) {
        if (pkColumns == null || pkColumns.isEmpty()) {
            throw new ServiceException("缺少主键条件，无法定位行");
        }
        List<String> where = new ArrayList<>();
        List<Object> params = new ArrayList<>();
        for (Map.Entry<String, Object> e : pkColumns.entrySet()) {
            where.add(IdentifierValidator.quote(e.getKey()) + " = ?");
            params.add(e.getValue());
        }
        String sql = "SELECT * FROM " + qualified(schema, table)
                + " WHERE " + String.join(" AND ", where);
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params.toArray());
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Integer countByPk(JdbcTemplate jdbc, String schema, String table,
                              Map<String, Object> pkColumns) {
        if (pkColumns == null || pkColumns.isEmpty()) {
            return null;
        }
        List<String> where = new ArrayList<>();
        List<Object> params = new ArrayList<>();
        for (Map.Entry<String, Object> e : pkColumns.entrySet()) {
            where.add(IdentifierValidator.quote(e.getKey()) + " = ?");
            params.add(e.getValue());
        }
        try {
            return jdbc.queryForObject("SELECT count(*) FROM " + qualified(schema, table)
                    + " WHERE " + String.join(" AND ", where), Integer.class, params.toArray());
        } catch (Exception e) {
            return null;
        }
    }

    /** 查列类型（与 TableObjectServiceImpl 同源，都用 format_type） */
    private String currentColumnType(JdbcTemplate jdbc, String schema, String table, String column) {
        String sql = "SELECT format_type(a.atttypid, a.atttypmod) "
                + "FROM pg_attribute a JOIN pg_class c ON c.oid = a.attrelid "
                + "JOIN pg_namespace n ON n.oid = c.relnamespace "
                + "WHERE n.nspname = ? AND c.relname = ? AND a.attname = ? AND a.attnum > 0 "
                + "AND NOT a.attisdropped";
        List<String> types = jdbc.queryForList(sql, String.class, schema, table, column);
        return types.isEmpty() ? null : types.get(0);
    }

    private JdbcTemplate jdbcTemplate(Long connectionId) {
        // 20261123-chenweihua：行数据维护直接写外部库，绕过 MyBatis 插件链，故走受演示模式守卫的实例
        return org.flowengine.common.mybatis.demo.DemoModeJdbcTemplate.wrap(resolveDataSource(connectionId));
    }

    /**
     * 解析（并缓存）某个连接对应的 {@link javax.sql.DataSource}。
     *
     * <p>🔴 20261014-chenweihua：从 {@link #jdbcTemplate(Long)} 抽出来，因为**批量事务必须拿到
     * 同一个 DataSource 实例**当作事务键 —— {@code DataSourceUtils} 是按 DataSource 对象
     * 绑定连接的，若每次都 new 一个 DataSource，事务里的事务与 JdbcTemplate 取到的连接不是同一条，
     * 回滚就只会回滚「最后一条」。</p>
     *
     * <p>这里返回的实例由注册表按 {@code "db_conn_" + connectionId} 缓存 ⇒ 同一连接多次调用
     * 拿到的是同一个对象，可以安全地作为事务键。</p>
     */
    private javax.sql.DataSource resolveDataSource(Long connectionId) {
        var connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            throw new ServiceException("数据库连接不存在: " + connectionId);
        }
        return dataSourceRegistry.getOrCreateDataSource(
                "db_conn_" + connectionId,
                connection.getJdbcUrl(),
                connection.getUsername(),
                passwordEncryptor.decrypt(connection.getPassword()),
                getDriverClassName(connection.getConnectionType()),
                connection.getMaxPoolSize() != null ? connection.getMaxPoolSize() : 10,
                connection.getConnectionTimeout() != null ? connection.getConnectionTimeout() : 30000,
                connection.getQueryTimeout() != null ? connection.getQueryTimeout() : 30000
        );
    }

    private String getDriverClassName(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "MYSQL" -> "com.mysql.cj.jdbc.Driver";
            case "POSTGRESQL" -> "org.postgresql.Driver";
            case "ORACLE" -> "oracle.jdbc.OracleDriver";
            case "SQLSERVER" -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            default -> "org.postgresql.Driver";
        };
    }

    private String rootMessage(Throwable e) {
        Throwable cur = e;
        int depth = 0;
        while (cur != null && depth < 5) {
            if (cur.getMessage() != null && !cur.getMessage().isBlank()) {
                return cur.getMessage();
            }
            cur = cur.getCause() == cur ? null : cur.getCause();
            depth++;
        }
        return e.getClass().getSimpleName();
    }
}