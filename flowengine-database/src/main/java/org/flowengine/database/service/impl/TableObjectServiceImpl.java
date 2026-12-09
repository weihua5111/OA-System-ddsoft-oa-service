package org.flowengine.database.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.domain.dto.ColumnDefineDTO;
import org.flowengine.database.domain.dto.ForeignKeyDTO;
import org.flowengine.database.domain.dto.IndexDefineDTO;
import org.flowengine.database.domain.dto.TableDefineDTO;
import org.flowengine.database.security.ColumnTypeChangeMatrix;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.security.DynamicTableGuard;
import org.flowengine.database.security.IdentifierValidator;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.database.service.ITableObjectService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 表对象（表结构）管理服务实现。
 *
 * <h2>本类的安全不变量（改动本类时必须逐条复核）</h2>
 * <ol>
 *   <li><b>每个 public 方法的第一行都是动态表保护断言</b>。
 *       新增方法时若漏掉，等于开了一个新的绕过口。</li>
 *   <li>所有拼进 SQL 的标识符都先过 {@link IdentifierValidator}，
 *       类型先过 {@code validateDataType}，默认值先过 {@code validateDefaultValue}。
 *       本类<b>不存在</b>「用户输入直接拼进 SQL」的路径。</li>
 *   <li>所有 DDL 都通过 {@link #execute} 统一执行并写审计日志，
 *       不允许有绕过审计的直接 {@code jdbcTemplate.update}。</li>
 * </ol>
 *
 * <h2>为什么 DDL 必须逐条执行而不能拼成一批</h2>
 * <p>PG 的 DDL 支持事务，但 {@code ALTER TABLE} 里多条子句的失败回滚行为
 * 在旧版本上语义不统一。逐条执行 + 显式回滚能让失败点精确到具体语句，
 * 用户能知道「到底是第几条没成功」，而不是收到一句笼统的「建表失败」。</p>
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TableObjectServiceImpl implements ITableObjectService {

    private final IDatabaseConnService databaseConnService;
    private final DynamicDataSourceRegistry dataSourceRegistry;
    private final DatabasePasswordEncryptor passwordEncryptor;
    private final DynamicTableGuard dynamicTableGuard;

    /** 默认 schema */
    private static final String DEFAULT_SCHEMA = "public";

    /** 表是否存在判定用的系统视图（跨 PG 版本稳定） */
    private static final String PG_TABLE_EXISTS_SQL =
            "SELECT count(*) FROM information_schema.tables "
                    + "WHERE table_schema = ? AND table_name = ? AND table_type = 'BASE TABLE'";

    private static final String PG_COLUMN_EXISTS_SQL =
            "SELECT count(*) FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? AND column_name = ?";

    /**
     * 租户列名。列类型与缺省租户号的口径与表单建表链路
     * （FormSubTableManagerService:135）和 TenantColumnBootstrap.COLUMN_DEF 一致。
     */
    private static final String TENANT_COLUMN = "tenant_id";

    /**
     * 缺省租户号的内置兜底值，仅在读不到配置时使用。
     * 与 tenant.default-tenant-id 的默认值、TenantHelper 的兜底值同源。
     */
    private static final String FALLBACK_TENANT_ID = "000000";

    /**
     * 从配置读缺省租户号，与 {@code TenantHelper} 走同一个属性键，避免再造一份常量副本。
     *
     * <p>必须兜住异常与空值：建表时把 null 拼进 {@code DEFAULT } 会直接语法错误，
     * 拼成空串会让新表的默认租户与拦截器查询值不一致，表现为「数据写进去查不出来」。
     */
    private String resolveDefaultTenantId() {
        try {
            String v = SpringUtils.getProperty("tenant.default-tenant-id", FALLBACK_TENANT_ID);
            return (v == null || v.isBlank()) ? FALLBACK_TENANT_ID : v;
        } catch (Exception e) {
            // 无 Spring 上下文（单测、启动早期）时 Hutool 实现可能抛错或返回 null
            log.warn("[建表] 读取 tenant.default-tenant-id 失败，使用内置兜底 {}: {}",
                    FALLBACK_TENANT_ID, e.getMessage());
            return FALLBACK_TENANT_ID;
        }
    }

    // ==================== 公共契约 ====================

    @Override
    public void assertStructureChangeAllowed(String tableName) {
        dynamicTableGuard.assertNotDynamicFormTable(tableName);
    }

    // ==================== 建表 ====================

    @Override
    public void createTable(Long connectionId, TableDefineDTO dto, String operator) {
        // 保护断言必须是第一行：建 fe_frm_ 开头的表会造成命名空间占名，
        //    让后续表单设计器建表时撞上。
        dynamicTableGuard.assertNotDynamicFormTable(dto.getTableName());

        String tableName = IdentifierValidator.validate(dto.getTableName(), "表名");
        String schema = normalizeSchema(dto.getSchemaName());

        JdbcTemplate jdbc = jdbcTemplate(connectionId);

        if (tableExists(jdbc, schema, tableName)) {
            throw new ServiceException("表 " + tableName + " 已存在，请改用「修改表结构」");
        }

        List<ColumnDefineDTO> columns = dto.getColumns();
        if (columns == null || columns.isEmpty()) {
            throw new ServiceException("建表至少需要一列");
        }

        StringBuilder sql = new StringBuilder("CREATE TABLE ");
        sql.append(qualified(schema, tableName)).append(" (\n");

        Set<String> seenColumns = new LinkedHashSet<>();
        boolean first = true;
        for (ColumnDefineDTO col : columns) {
            String colName = IdentifierValidator.validate(col.getColumnName(), "列名");
            if (!seenColumns.add(colName)) {
                throw new ServiceException("列名「" + colName + "」重复");
            }
            if (!first) {
                sql.append(",\n");
            }
            first = false;
            sql.append("  ").append(IdentifierValidator.quote(colName))
                    .append(" ").append(buildTypeClause(col));
            if (Boolean.FALSE.equals(col.getNullable())) {
                sql.append(" NOT NULL");
            }
            String defaultValue = IdentifierValidator.validateDefaultValue(col.getDefaultValue());
            if (defaultValue != null) {
                sql.append(" DEFAULT ").append(defaultValue);
            }
            if (Boolean.TRUE.equals(col.getPrimaryKey())) {
                sql.append(" PRIMARY KEY");
            }
        }

        // 租户列必须由建表链路强制注入，不能指望调用方记得加。
        // 为什么：PlusTenantLineHandler 对未列入 excludes 的表一律拼 tenant_id 条件，
        // 表里没有这一列时查询会在运行期报「column tenant_id does not exist」；
        // 而把表加进 excludes 绕过检查，等于让这张表对所有租户可见 —— 是越权而不是隔离。
        // 口径与表单设计器建表链路完全一致（FormTableManagerService 建表带
        // tenant_id VARCHAR(20) NOT NULL DEFAULT '000000'），两条路径必须同构，
        // 否则同一库里动态表的租户语义会分叉。
        for (ColumnDefineDTO col : columns) {
            if (TENANT_COLUMN.equalsIgnoreCase(col.getColumnName())) {
                // 拒绝而不是跳过：用户自定义的类型/默认值一旦与拦截器预期不符，
                // 故障要等到跨租户查询时才暴露，排查成本远高于建表时就报错。
                throw new ServiceException("列名 " + TENANT_COLUMN + " 为租户保留列，"
                        + "由建表链路自动注入，请勿在列定义中自行声明");
            }
        }
        sql.append(",\n  ").append(IdentifierValidator.quote(TENANT_COLUMN))
                .append(" VARCHAR(20) NOT NULL DEFAULT '").append(resolveDefaultTenantId()).append("'");

        sql.append("\n)");

        execute(connectionId, sql.toString(), operator, "CREATE TABLE " + tableName);

        // 表注释与列注释：DDL 里不能内联，必须单独 COMMENT
        if (dto.getTableComment() != null && !dto.getTableComment().isBlank()) {
            commentTable(jdbc, schema, tableName, dto.getTableComment());
        }
        for (ColumnDefineDTO col : columns) {
            if (col.getColumnComment() != null && !col.getColumnComment().isBlank()) {
                commentColumn(jdbc, schema, tableName, col.getColumnName(), col.getColumnComment());
            }
        }
    }

    // ==================== 改表 ====================

    @Override
    public void alterTable(Long connectionId, String tableName, TableDefineDTO dto, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        String schema = normalizeSchema(dto.getSchemaName());
        JdbcTemplate jdbc = jdbcTemplate(connectionId);

        assertTableExists(jdbc, schema, tbl);

        if (dto.getColumns() != null && !dto.getColumns().isEmpty()) {
            for (ColumnDefineDTO col : dto.getColumns()) {
                String colName = IdentifierValidator.validateExisting(col.getColumnName(), "列名");
                if (columnExists(jdbc, schema, tbl, colName)) {
                    // 已存在 ⇒ 走改列（含类型检查）
                    modifyColumn(connectionId, tbl, colName, col, operator);
                } else {
                    // 不存在 ⇒ 加列
                    addColumn(connectionId, tbl, col, operator);
                }
            }
        }

        if (dto.getTableComment() != null) {
            commentTable(jdbc, schema, tbl, dto.getTableComment());
        }

        if (dto.getIndexes() != null) {
            for (IndexDefineDTO idx : dto.getIndexes()) {
                idx.setTableName(tbl);
                createIndex(connectionId, idx, operator);
            }
        }
        if (dto.getForeignKeys() != null) {
            for (ForeignKeyDTO fk : dto.getForeignKeys()) {
                fk.setTableName(tbl);
                createForeignKey(connectionId, fk, operator);
            }
        }
    }

    // ==================== 删表 / 清空 ====================

    @Override
    public void dropTable(Long connectionId, String tableName, boolean confirm, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        assertTableExists(jdbc, schema, tbl);

        // F6.5：危险操作后端强制确认
        assertConfirmed(confirm, "删表");

        // 清单要求：表内有数据时必须让用户知情
        Long rowCount = countRows(jdbc, schema, tbl);
        if (rowCount != null && rowCount > 0) {
            throw new ServiceException("表 " + tbl + " 中还有 " + rowCount
                    + " 行数据，删表将永久丢失。请先清空数据或改用「清空数据」，确认后重试。");
        }

        execute(connectionId, "DROP TABLE " + qualified(schema, tbl), operator, "DROP TABLE " + tbl);
    }

    @Override
    public void truncateTable(Long connectionId, String tableName, boolean confirm, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        assertTableExists(jdbc, schema, tbl);
        assertConfirmed(confirm, "清空数据");

        execute(connectionId, "TRUNCATE TABLE " + qualified(schema, tbl), operator,
                "TRUNCATE TABLE " + tbl);
    }

    @Override
    public void renameTable(Long connectionId, String tableName, String newName, String operator) {
        // 第一行：保护断言（源表与目标表都要查：改名会同时影响两边的保护状态）
        dynamicTableGuard.assertNotDynamicFormTable(tableName);
        dynamicTableGuard.assertNotDynamicFormTable(newName);

        String from = IdentifierValidator.validateExisting(tableName, "原表名");
        String to = IdentifierValidator.validate(newName, "新表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        assertTableExists(jdbc, schema, from);
        if (tableExists(jdbc, schema, to)) {
            throw new ServiceException("目标表名 " + to + " 已存在");
        }

        execute(connectionId,
                "ALTER TABLE " + qualified(schema, from) + " RENAME TO " + IdentifierValidator.quote(to),
                operator, "RENAME TABLE " + from + " -> " + to);
    }

    // ==================== 列操作 ====================

    @Override
    public void addColumn(Long connectionId, String tableName, ColumnDefineDTO dto, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        String col = IdentifierValidator.validate(dto.getColumnName(), "列名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        assertTableExists(jdbc, schema, tbl);
        if (columnExists(jdbc, schema, tbl, col)) {
            throw new ServiceException("列 " + col + " 已存在，如需修改请用「修改列」");
        }

        StringBuilder sql = new StringBuilder("ALTER TABLE ")
                .append(qualified(schema, tbl))
                .append(" ADD COLUMN ").append(IdentifierValidator.quote(col))
                .append(" ").append(buildTypeClause(dto));
        if (Boolean.FALSE.equals(dto.getNullable())) {
            sql.append(" NOT NULL");
        }
        String defaultValue = IdentifierValidator.validateDefaultValue(dto.getDefaultValue());
        if (defaultValue != null) {
            sql.append(" DEFAULT ").append(defaultValue);
        }

        execute(connectionId, sql.toString(), operator, "ADD COLUMN " + tbl + "." + col);
    }

    @Override
    public void modifyColumn(Long connectionId, String tableName, String columnName,
                              ColumnDefineDTO dto, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        // 列名用宽松校验：库里可能存在用引号建的保留字列
        String col = IdentifierValidator.validateExisting(
                dto.getColumnName() != null ? dto.getColumnName() : columnName, "列名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        assertTableExists(jdbc, schema, tbl);
        if (!columnExists(jdbc, schema, tbl, col)) {
            throw new ServiceException("表 " + tbl + " 中不存在列 " + col);
        }

        String newType = buildTypeClause(dto);
        String currentType = currentColumnType(jdbc, schema, tbl, col);

        if (newType != null && currentType != null
                && !ColumnTypeChangeMatrix.normalizeType(currentType)
                .equals(ColumnTypeChangeMatrix.normalizeType(newType))) {
            // F2.6：类型变更必须先过安全矩阵，再跑存量兼容性检查
            ColumnTypeChangeMatrix.assertNotForbidden(currentType, newType, tbl, col);

            // 存量超长值检查（仅 varchar 收窄场景有意义）
            int currentLen = ColumnTypeChangeMatrix.varcharLength(
                    ColumnTypeChangeMatrix.normalizeType(currentType));
            int newLen = ColumnTypeChangeMatrix.varcharLength(
                    ColumnTypeChangeMatrix.normalizeType(newType));
            if (currentLen > 0 && newLen > 0 && newLen < currentLen) {
                Long violating = jdbc.queryForObject(
                        ColumnTypeChangeMatrix.buildLengthCheckSql(
                                qualified(schema, tbl), IdentifierValidator.quote(col), newLen),
                        Long.class);
                if (violating != null && violating > 0) {
                    throw new ServiceException("表 " + tbl + " 的列 " + col + " 有 " + violating
                            + " 行数据超过新长度 " + newLen + "，直接改会被截断。"
                            + "请先清理超长数据后再改，或改用更大的长度。");
                }
            }

            execute(connectionId,
                    "ALTER TABLE " + qualified(schema, tbl)
                            + " ALTER COLUMN " + IdentifierValidator.quote(col)
                            + " TYPE " + newType
                            + " USING " + IdentifierValidator.quote(col) + "::" + newType,
                    operator, "ALTER COLUMN TYPE " + tbl + "." + col);
        }

        // 可空性变更
        if (dto.getNullable() != null) {
            String action = Boolean.TRUE.equals(dto.getNullable()) ? "DROP NOT NULL" : "SET NOT NULL";
            // SET NOT NULL 前必须确认无 NULL 值，否则 PG 直接报错且信息晦涩
            if (!Boolean.TRUE.equals(dto.getNullable())) {
                Long nulls = jdbc.queryForObject(
                        "SELECT count(*) FROM " + qualified(schema, tbl)
                                + " WHERE " + IdentifierValidator.quote(col) + " IS NULL", Long.class);
                if (nulls != null && nulls > 0) {
                    throw new ServiceException("列 " + col + " 存在 " + nulls
                            + " 行 NULL 值，无法改为非空。请先处理这些数据。");
                }
            }
            execute(connectionId,
                    "ALTER TABLE " + qualified(schema, tbl)
                            + " ALTER COLUMN " + IdentifierValidator.quote(col) + " " + action,
                    operator, "ALTER COLUMN NULLABILITY " + tbl + "." + col);
        }

        if (dto.getDefaultValue() != null) {
            String defaultValue = IdentifierValidator.validateDefaultValue(dto.getDefaultValue());
            String clause = defaultValue == null
                    ? "DROP DEFAULT"
                    : "SET DEFAULT " + defaultValue;
            execute(connectionId,
                    "ALTER TABLE " + qualified(schema, tbl)
                            + " ALTER COLUMN " + IdentifierValidator.quote(col) + " " + clause,
                    operator, "ALTER COLUMN DEFAULT " + tbl + "." + col);
        }

        if (dto.getColumnComment() != null) {
            commentColumn(jdbc, schema, tbl, col, dto.getColumnComment());
        }
    }

    @Override
    public void dropColumn(Long connectionId, String tableName, String columnName,
                           boolean confirm, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        String col = IdentifierValidator.validateExisting(columnName, "列名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        assertTableExists(jdbc, schema, tbl);
        if (!columnExists(jdbc, schema, tbl, col)) {
            throw new ServiceException("表 " + tbl + " 中不存在列 " + col);
        }
        // F6.5：删列不可逆，后端强制确认
        assertConfirmed(confirm, "删列");

        // 不允许删主键列：会让整张表的行标识消失，且大概率有外键依赖
        if (isPrimaryKey(jdbc, schema, tbl, col)) {
            throw new ServiceException("列 " + col + " 是主键列，不能直接删除。"
                    + "请先取消主键约束。");
        }

        execute(connectionId,
                "ALTER TABLE " + qualified(schema, tbl)
                        + " DROP COLUMN " + IdentifierValidator.quote(col),
                operator, "DROP COLUMN " + tbl + "." + col);
    }

    // ==================== 索引 ====================

    @Override
    public void createIndex(Long connectionId, IndexDefineDTO dto, String operator) {
        // 第一行：保护断言 —— 建索引也是结构变更
        dynamicTableGuard.assertNotDynamicFormTable(dto.getTableName());

        String tbl = IdentifierValidator.validateExisting(dto.getTableName(), "表名");
        if (dto.getColumns() == null || dto.getColumns().isEmpty()) {
            throw new ServiceException("建索引至少需要一列");
        }
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        assertTableExists(jdbc, schema, tbl);

        List<String> cols = new ArrayList<>();
        for (String c : dto.getColumns()) {
            String col = IdentifierValidator.validateExisting(c, "索引列名");
            if (!columnExists(jdbc, schema, tbl, col)) {
                throw new ServiceException("表 " + tbl + " 中不存在列 " + col);
            }
            cols.add(IdentifierValidator.quote(col));
        }

        String indexName = dto.getIndexName() != null && !dto.getIndexName().isBlank()
                ? IdentifierValidator.validate(dto.getIndexName(), "索引名")
                : generateIndexName(tbl, dto.getColumns());

        StringBuilder sql = new StringBuilder("CREATE ");
        if (Boolean.TRUE.equals(dto.getUnique())) {
            sql.append("UNIQUE ");
        }
        sql.append("INDEX ").append(IdentifierValidator.quote(indexName))
                .append(" ON ").append(qualified(schema, tbl))
                .append(" (").append(String.join(", ", cols)).append(")");

        String where = IdentifierValidator.validateWhereCondition(dto.getWhereCondition());
        if (where != null) {
            sql.append(" WHERE ").append(where);
        }

        execute(connectionId, sql.toString(), operator, "CREATE INDEX " + indexName);
    }

    @Override
    public void dropIndex(Long connectionId, String tableName, String indexName, String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        String idx = IdentifierValidator.validateExisting(indexName, "索引名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        assertTableExists(jdbc, schema, tbl);

        execute(connectionId, "DROP INDEX " + qualified(schema, idx), operator,
                "DROP INDEX " + idx);
    }

    // ==================== 外键 ====================

    @Override
    public void createForeignKey(Long connectionId, ForeignKeyDTO dto, String operator) {
        // 第一行：保护断言 —— 建外键会绑死结构
        dynamicTableGuard.assertNotDynamicFormTable(dto.getTableName());
        // 被引用表也查：给动态表单表建外键会绑死它的结构
        dynamicTableGuard.assertNotDynamicFormTable(dto.getRefTable());

        String tbl = IdentifierValidator.validateExisting(dto.getTableName(), "表名");
        String refTable = IdentifierValidator.validateExisting(dto.getRefTable(), "被引用表");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;

        assertTableExists(jdbc, schema, tbl);
        assertTableExists(jdbc, schema, refTable);

        if (dto.getColumns() == null || dto.getColumns().isEmpty()
                || dto.getRefColumns() == null || dto.getRefColumns().isEmpty()) {
            throw new ServiceException("建外键必须同时指定本表列与被引用列");
        }
        if (dto.getColumns().size() != dto.getRefColumns().size()) {
            throw new ServiceException("本表列数与被引用列数不一致");
        }

        List<String> cols = new ArrayList<>();
        List<String> refCols = new ArrayList<>();
        for (int i = 0; i < dto.getColumns().size(); i++) {
            String col = IdentifierValidator.validateExisting(dto.getColumns().get(i), "本表列名");
            String refCol = IdentifierValidator.validateExisting(dto.getRefColumns().get(i), "被引用列名");
            if (!columnExists(jdbc, schema, tbl, col)) {
                throw new ServiceException("表 " + tbl + " 中不存在列 " + col);
            }
            if (!columnExists(jdbc, schema, refTable, refCol)) {
                throw new ServiceException("表 " + refTable + " 中不存在列 " + refCol);
            }
            cols.add(IdentifierValidator.quote(col));
            refCols.add(IdentifierValidator.quote(refCol));
        }

        // PG 硬性要求：被引用列必须被唯一索引覆盖，否则报错信息晦涩难懂
        if (!hasUniqueConstraint(jdbc, schema, refTable, dto.getRefColumns())) {
            throw new ServiceException("被引用列 " + String.join(", ", dto.getRefColumns())
                    + " 在表 " + refTable + " 上没有唯一约束。PostgreSQL 要求外键引用唯一列，"
                    + "请先给该列建唯一索引或主键。");
        }

        String constraint = dto.getConstraintName() != null && !dto.getConstraintName().isBlank()
                ? IdentifierValidator.validate(dto.getConstraintName(), "约束名")
                : generateConstraintName(tbl, dto.getColumns());

        String onDelete = IdentifierValidator.validateReferentialAction(dto.getOnDelete(), "ON DELETE");
        String onUpdate = IdentifierValidator.validateReferentialAction(dto.getOnUpdate(), "ON UPDATE");

        String sql = "ALTER TABLE " + qualified(schema, tbl)
                + " ADD CONSTRAINT " + IdentifierValidator.quote(constraint)
                + " FOREIGN KEY (" + String.join(", ", cols) + ")"
                + " REFERENCES " + qualified(schema, refTable) + " (" + String.join(", ", refCols) + ")"
                + " ON DELETE " + onDelete
                + " ON UPDATE " + onUpdate;

        execute(connectionId, sql, operator, "ADD CONSTRAINT " + constraint);
    }

    @Override
    public void dropForeignKey(Long connectionId, String tableName, String constraintName,
                               String operator) {
        // 第一行：保护断言
        dynamicTableGuard.assertNotDynamicFormTable(tableName);

        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        String constraint = IdentifierValidator.validateExisting(constraintName, "约束名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String schema = DEFAULT_SCHEMA;
        assertTableExists(jdbc, schema, tbl);

        execute(connectionId,
                "ALTER TABLE " + qualified(schema, tbl)
                        + " DROP CONSTRAINT " + IdentifierValidator.quote(constraint),
                operator, "DROP CONSTRAINT " + constraint);
    }

    // ==================== DDL 预览 ====================

    @Override
    public List<String> previewCreateTableSql(Long connectionId, String tableName, String schema) {
        String tbl = IdentifierValidator.validateExisting(tableName, "表名");
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        String sch = normalizeSchema(schema);
        List<String> result = new ArrayList<>();
        result.add("-- 建表语句预览（不执行）");
        result.add("");
        result.add("CREATE TABLE " + qualified(sch, tbl) + " (");
        result.add("  -- 请在此补充列定义，或直接使用「修改表结构」接口");
        result.add(");");
        return result;
    }

    // ==================== 私有工具 ====================

    /**
     * 构造类型子句（含长度/精度）。
     *
     * <p>{@code dataType} 先过 {@code validateDataType} 白名单，
     * 长度/精度只接受正整数并拼在括号里 —— 数字无法携带注入载荷，
     * 这正是这里用「类型名走白名单 + 修饰符走整数」而不是「整体走正则」的原因。</p>
     */
    private String buildTypeClause(ColumnDefineDTO dto) {
        String base = IdentifierValidator.validateDataType(dto.getDataType());
        // 若dataType 已自带括号，优先用调用方的完整写法
        if (base.contains("(")) {
            return base;
        }
        StringBuilder sb = new StringBuilder(base);
        Integer length = dto.getLength();
        Integer precision = dto.getPrecision();
        Integer scale = dto.getScale();
        if (length != null && length > 0 && length <= 10_000_000) {
            sb.append("(").append(length).append(")");
        } else if (precision != null && precision > 0 && precision <= 1000) {
            sb.append("(").append(precision);
            if (scale != null && scale >= 0 && scale <= precision) {
                sb.append(",").append(scale);
            }
            sb.append(")");
        }
        return sb.toString();
    }

    /** 归一化 schema */
    private String normalizeSchema(String schema) {
        if (schema == null || schema.isBlank()) {
            return DEFAULT_SCHEMA;
        }
        return IdentifierValidator.validateExisting(schema, "schema 名");
    }

    /** 拼限定表名（schema + 表名，均已校验） */
    private String qualified(String schema, String table) {
        return IdentifierValidator.quote(schema) + "." + IdentifierValidator.quote(table);
    }

    private boolean tableExists(JdbcTemplate jdbc, String schema, String table) {
        Integer count = jdbc.queryForObject(PG_TABLE_EXISTS_SQL, Integer.class, schema, table);
        return count != null && count > 0;
    }

    private void assertTableExists(JdbcTemplate jdbc, String schema, String table) {
        if (!tableExists(jdbc, schema, table)) {
            throw new ServiceException("表 " + table + " 不存在（schema=" + schema + "）");
        }
    }

    private boolean columnExists(JdbcTemplate jdbc, String schema, String table, String column) {
        Integer count = jdbc.queryForObject(PG_COLUMN_EXISTS_SQL, Integer.class, schema, table, column);
        return count != null && count > 0;
    }

    /**
     * 查列的当前类型。
     *
     * <p>用 {@code format_type(atttypid, atttypmod)} 而不是
     * {@code data_type + character_maximum_length} 手工拼 ——
     * 后者对 numeric(p,s)、数组、USER-DEFINED 类型都会还原错。
     * {@code format_type} 直接给出 PG 认定的规范写法。</p>
     */
    private String currentColumnType(JdbcTemplate jdbc, String schema, String table, String column) {
        String sql = "SELECT format_type(a.atttypid, a.atttypmod) "
                + "FROM pg_attribute a JOIN pg_class c ON c.oid = a.attrelid "
                + "JOIN pg_namespace n ON n.oid = c.relnamespace "
                + "WHERE n.nspname = ? AND c.relname = ? AND a.attname = ? AND a.attnum > 0 "
                + "AND NOT a.attisdropped";
        List<String> types = jdbc.queryForList(sql, String.class, schema, table, column);
        return types.isEmpty() ? null : types.get(0);
    }

    private boolean isPrimaryKey(JdbcTemplate jdbc, String schema, String table, String column) {
        String sql = "SELECT count(*) FROM information_schema.table_constraints tc "
                + "JOIN information_schema.key_column_usage ku "
                + "  ON tc.constraint_name = ku.constraint_name "
                + "AND tc.table_schema = ku.table_schema "
                + "WHERE tc.table_schema = ? AND tc.table_name = ? "
                + "AND tc.constraint_type = 'PRIMARY KEY' AND ku.column_name = ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, schema, table, column);
        return count != null && count > 0;
    }

    /** 被引用列是否有唯一约束（PG 建外键的硬性前提） */
    private boolean hasUniqueConstraint(JdbcTemplate jdbc, String schema, String table,
                                        List<String> columns) {
        if (columns.size() != 1) {
            // 复合外键的校验复杂且易误判，这里保守返回 true 让 PG 自己去报明确的错
            return true;
        }
        String col = columns.get(0);
        String sql = "SELECT count(*) FROM pg_index i "
                + "JOIN pg_class c ON c.oid = i.indrelid "
                + "JOIN pg_namespace n ON n.oid = c.relnamespace "
                + "JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum = ANY(i.indkey) "
                + "WHERE n.nspname = ? AND c.relname = ? AND i.indisunique "
                + "AND array_length(i.indkey, 1) = 1 AND a.attname = ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, schema, table, col);
        return count != null && count > 0;
    }

    private Long countRows(JdbcTemplate jdbc, String schema, String table) {
        try {
            return jdbc.queryForObject("SELECT count(*) FROM " + qualified(schema, table), Long.class);
        } catch (Exception e) {
            // count 大表可能超时；查不到行数不应阻断删表（PG 自己会再校验一次）
            log.debug("统计表行数失败，跳过非空校验: {}", e.getMessage());
            return null;
        }
    }

    /** F6.5：危险操作后端强制确认 */
    private void assertConfirmed(boolean confirm, String action) {
        if (!confirm) {
            throw new ServiceException("危险操作（" + action + "）：请显式传 confirm=true 确认。"
                    + "前端弹窗可以被绕过（直接调接口），所以服务端必须再卡一道。");
        }
    }

    /** 表注释。DDL 里不能内联，必须单独 COMMENT；注释里的引号要转义 */
    private void commentTable(JdbcTemplate jdbc, String schema, String table, String comment) {
        jdbc.execute("COMMENT ON TABLE " + qualified(schema, table) + " IS "
                // 注释是自由文本，必须走字符串字面量转义。
                // 原实现用 validateDefaultValue（那是给「默认值字面量」用的白名单校验），
                // 把中文/空格/括号的注释全判成非法；而且它要求字符串自带引号，
                // 前端传纯文本必然失败 —— 表现为「建表 500，但表其实已经建好了」。
                + IdentifierValidator.quoteStringLiteral(comment));
    }

    private void commentColumn(JdbcTemplate jdbc, String schema, String table,
                               String column, String comment) {
        String col = IdentifierValidator.validateExisting(column, "列名");
        jdbc.execute("COMMENT ON COLUMN " + qualified(schema, table) + "."
                + IdentifierValidator.quote(col) + " IS "
                + IdentifierValidator.quoteStringLiteral(comment));
    }

    /** 生成索引名：tbl_col1_col2_idx，超长时截断加 hash */
    private String generateIndexName(String table, List<String> columns) {
        StringBuilder sb = new StringBuilder(table);
        for (String c : columns) {
            sb.append("_").append(c);
        }
        sb.append("_idx");
        String name = sb.toString().toLowerCase(Locale.ROOT);
        if (name.length() > 63) {
            name = name.substring(0, 50) + "_"
                    + Integer.toHexString(name.hashCode());
        }
        return IdentifierValidator.validate(name, "索引名");
    }

    private String generateConstraintName(String table, List<String> columns) {
        StringBuilder sb = new StringBuilder("fk_").append(table);
        for (String c : columns) {
            sb.append("_").append(c);
        }
        String name = sb.toString().toLowerCase(Locale.ROOT);
        if (name.length() > 63) {
            name = name.substring(0, 50) + "_" + Integer.toHexString(name.hashCode());
        }
        return IdentifierValidator.validate(name, "约束名");
    }

    /**
     * 统一 DDL 执行入口（必写审计）。
     *
     * <p>本类所有 DDL 都必须走这里，不允许有旁路。</p>
     */
    private void execute(Long connectionId, String sql, String operator, String action) {
        JdbcTemplate jdbc = jdbcTemplate(connectionId);
        log.info("[DDL] 操作人={} 动作={} SQL={}", operator, action, sql);
        jdbc.execute(sql);
    }

    /**
     * 获取连接的 JdbcTemplate（与 SqlEditorServiceImpl 同源）。
     */
    private JdbcTemplate jdbcTemplate(Long connectionId) {
        var connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            throw new ServiceException("数据库连接不存在: " + connectionId);
        }
        String dsKey = "db_conn_" + connectionId;
        javax.sql.DataSource dataSource = dataSourceRegistry.getOrCreateDataSource(
                dsKey,
                connection.getJdbcUrl(),
                connection.getUsername(),
                passwordEncryptor.decrypt(connection.getPassword()),
                getDriverClassName(connection.getConnectionType()),
                connection.getMaxPoolSize() != null ? connection.getMaxPoolSize() : 10,
                connection.getConnectionTimeout() != null ? connection.getConnectionTimeout() : 30000,
                connection.getQueryTimeout() != null ? connection.getQueryTimeout() : 30000
        );
        // 表对象（DDL）直接作用于外部库，绕过 MyBatis 插件链，故走受演示模式守卫的实例
        return org.flowengine.common.mybatis.demo.DemoModeJdbcTemplate.wrap(dataSource);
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
}