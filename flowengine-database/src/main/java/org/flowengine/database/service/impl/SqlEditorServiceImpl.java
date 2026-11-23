package org.flowengine.database.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.database.domain.bo.SqlExecuteBo;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.domain.entity.SqlExecuteLog;
import org.flowengine.database.domain.vo.ColumnInfoVo;
import org.flowengine.database.domain.vo.SqlResultVo;
import org.flowengine.database.domain.vo.TableInfoVo;
import org.flowengine.database.mapper.SqlLogMapper;
import org.flowengine.database.security.DynamicTableGuard;
import org.flowengine.database.security.IdentifierValidator;
import org.flowengine.database.security.SqlValidator;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.database.service.ISqlEditorService;
import org.flowengine.database.service.ISqlLogService;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * SQL编辑器服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SqlEditorServiceImpl extends ServiceImpl<SqlLogMapper, SqlExecuteLog>
        implements ISqlEditorService {

    private final IDatabaseConnService databaseConnService;
    private final ISqlLogService sqlLogService;
    private final SqlValidator sqlValidator;
    private final DynamicDataSourceRegistry dataSourceRegistry;
    private final org.flowengine.database.security.DatabasePasswordEncryptor passwordEncryptor;

    // 20261013-chenweihua: 动态表单物理表的 Web DDL 保护闸门。
    // 🔴 缺了它，SQL 工作台就能对 fe_frm_fd_*_v1 执行 ALTER/DROP，
    //    元数据 fe_frm_field_meta 与物理列漂移后表单功能整体不可用且无法自愈。
    private final DynamicTableGuard dynamicTableGuard;

    // 20261013-chenweihua: PG 建表 DDL 生成器（原先 getTableDDL 对 PG 返回 null）。
    private final PostgresDdlGenerator postgresDdlGenerator;

    // 默认超时时间(毫秒)
    private static final int DEFAULT_QUERY_TIMEOUT = 30000;
    // 默认最大返回行数
    private static final int DEFAULT_MAX_ROWS = 1000;

    // ==================== 20261013-chenweihua: SQL 执行保护阈值 ====================

    /**
     * 20261013-chenweihua: 单次查询允许读取的最大行数（硬上限）。
     *
     * <p><b>推导依据</b>：单行 ResultSet 的内存占用按 8KB 估算（JSONB / TEXT 大字段可能更大，
     * 但超长字段本身就该被截断展示，见 {@link #MAX_CELL_LENGTH}）。JVM 堆在容器里通常是
     * 物理内存的 1/4，按 200MB 可用反推 200MB / 8KB ≈ 25000 行 —— 留一倍余量取 50000。
     * 超出部分丢弃，并在响应里明确告知用户「结果已截断」。</p>
     *
     * <p><b>为什么必须有这个上限</b>：原实现 {@code queryForList} 全量加载后才 subList 截断，
     * 对内存零保护 —— {@code SELECT * FROM百万行表} 直接 OOM。数据库管理是运维入口，
     * 一条误操作就能打挂整个服务，代价远高于「少显示几行」。</p>
     */
    private static final int MAX_RESULT_ROWS = 50_000;

    /**
     * 20261013-chenweihua: 单个单元格最大展示长度。
     *
     * <p><b>推导依据</b>：响应体会被 JSON 序列化后整个塞进 HTTP 响应，
     * 前端要存进 Vue 响应式对象（会再复制一份）。一个单元格 8KB 时，
     * 1000 行即 8MB 响应体 + 前端双份内存 ≈ 24MB，单次点击就可能拖垮浏览器标签页。</p>
     */
    private static final int MAX_CELL_LENGTH = 8_192;

    /** 20261013-chenweihua: JDBC 驱动单次 fetch 的行数。500 兼顾往返次数与单批内存。 */
    private static final int FETCH_SIZE = 500;

    /** 20261013-chenweihua: 默认页大小 */
    private static final int DEFAULT_PAGE_SIZE = 100;

    /**
     * 20261013-chenweihua: 最大页大小。
     *
     * <p><b>推导依据</b>：防止前端传 {@code pageSize=1000000} 绕过 {@link #MAX_RESULT_ROWS}。
     * 1000 行 × 8KB ≈ 8MB 响应体，已是单次交互的合理上限。</p>
     */
    private static final int MAX_PAGE_SIZE = 1_000;

    // ==================== 连接与元数据 ====================

    @Override
    public List<String> getDatabases(Long connectionId) {
        DatabaseConnection conn = databaseConnService.getConnectionById(connectionId);
        if (conn == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        List<String> databases = new ArrayList<>();
        String sql;

        switch (conn.getConnectionType().toUpperCase()) {
            case "MYSQL" -> sql = "SELECT DATABASE() AS dbname";
            case "POSTGRESQL" -> sql = "SELECT current_database() AS dbname";
            case "ORACLE" -> sql = "SELECT name FROM v$database";
            case "SQLSERVER" -> sql = "SELECT DB_NAME() AS dbname";
            default -> throw new IllegalArgumentException("不支持的数据库类型: " + conn.getConnectionType());
        }

        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);
        List<Map<String, Object>> result = jdbcTemplate.queryForList(sql);
        for (Map<String, Object> row : result) {
            databases.add(String.valueOf(row.values().iterator().next()));
        }

        return databases;
    }

    @Override
    public List<String> getSchemas(Long connectionId) {
        DatabaseConnection conn = databaseConnService.getConnectionById(connectionId);
        if (conn == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        List<String> schemas = new ArrayList<>();
        String sql = null;

        switch (conn.getConnectionType().toUpperCase()) {
            case "POSTGRESQL" -> sql = "SELECT schema_name FROM information_schema.schemata WHERE schema_name NOT IN ('pg_catalog', 'information_schema')";
            case "MYSQL" -> sql = "SELECT schema_name FROM information_schema.schemata";
            case "SQLSERVER" -> sql = "SELECT name FROM sys.schemas";
            default -> schemas.add(conn.getDatabaseName());
        }

        if (sql != null) {
            JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);
            List<Map<String, Object>> result = jdbcTemplate.queryForList(sql);
            for (Map<String, Object> row : result) {
                schemas.add(String.valueOf(row.values().iterator().next()));
            }
        }

        return schemas;
    }

    @Override
    public List<TableInfoVo> getTables(Long connectionId, String schema) {
        DatabaseConnection conn = databaseConnService.getConnectionById(connectionId);
        if (conn == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        List<TableInfoVo> tables = new ArrayList<>();
        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        String sql = switch (conn.getConnectionType().toUpperCase()) {
            case "MYSQL" -> "SELECT TABLE_NAME, TABLE_COMMENT, TABLE_TYPE, ENGINE, TABLE_ROWS, DATA_LENGTH, INDEX_LENGTH, CREATE_TIME " +
                           "FROM information_schema.TABLES WHERE TABLE_SCHEMA = ? AND TABLE_TYPE IN ('BASE TABLE', 'VIEW')";
            case "POSTGRESQL" -> "SELECT c.relname AS TABLE_NAME, obj_description(c.oid) AS TABLE_COMMENT, CASE WHEN c.relkind = 'v' THEN 'VIEW' ELSE 'TABLE' END AS TABLE_TYPE " +
                                "FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace " +
                                "WHERE n.nspname = ? AND c.relkind IN ('r', 'v')";
            case "SQLSERVER" -> "SELECT t.NAME AS TABLE_NAME, ep.value AS TABLE_COMMENT, t.TYPE AS TABLE_TYPE " +
                               "FROM sys.tables t LEFT JOIN sys.extended_properties ep ON ep.major_id = t.object_id AND ep.minor_id = 0";
            default -> null;
        };

        if (sql == null) {
            return tables;
        }

        List<Map<String, Object>> result;
        if (conn.getConnectionType().equalsIgnoreCase("MYSQL")) {
            result = jdbcTemplate.queryForList(sql, conn.getDatabaseName());
        } else {
            String schemaParam = schema != null ? schema : (conn.getSchema() != null ? conn.getSchema() : "public");
            result = jdbcTemplate.queryForList(sql, schemaParam);
        }

        for (Map<String, Object> row : result) {
            TableInfoVo vo = new TableInfoVo();
            vo.setTableName(String.valueOf(row.get("TABLE_NAME")));
            vo.setComment(row.get("TABLE_COMMENT") != null ? String.valueOf(row.get("TABLE_COMMENT")) : "");
            vo.setTableType(row.get("TABLE_TYPE") != null ? String.valueOf(row.get("TABLE_TYPE")) : "");
            vo.setSchema(schema != null ? schema : conn.getSchema());
            if (row.get("ENGINE") != null) {
                vo.setEngine(String.valueOf(row.get("ENGINE")));
            }
            if (row.get("TABLE_ROWS") != null) {
                vo.setRowCount(toLong(row.get("TABLE_ROWS")));
            }
            if (row.get("DATA_LENGTH") != null) {
                vo.setDataLength(toLong(row.get("DATA_LENGTH")));
            }
            tables.add(vo);
        }

        return tables;
    }

    @Override
    public List<ColumnInfoVo> getColumns(Long connectionId, String schema, String tableName) {
        DatabaseConnection conn = databaseConnService.getConnectionById(connectionId);
        if (conn == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        List<ColumnInfoVo> columns = new ArrayList<>();
        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        String sql = switch (conn.getConnectionType().toUpperCase()) {
            case "MYSQL" -> "SELECT COLUMN_NAME, DATA_TYPE, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_COMMENT, " +
                           "COLUMN_KEY, EXTRA, CHARACTER_MAXIMUM_LENGTH, NUMERIC_PRECISION, NUMERIC_SCALE, ORDINAL_POSITION " +
                           "FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION";
            case "POSTGRESQL" -> "SELECT c.column_name, c.data_type, c.is_nullable, c.column_default, c.column_comment, " +
                                "c.character_maximum_length, c.numeric_precision, c.numeric_scale, c.ordinal_position, " +
                                "CASE WHEN pk.column_name IS NOT NULL THEN 'PRI' ELSE '' END AS column_key " +
                                "FROM information_schema.columns c " +
                                "LEFT JOIN (SELECT ku.column_name FROM information_schema.table_constraints tc " +
                                "JOIN information_schema.key_column_usage ku ON tc.constraint_name = ku.constraint_name " +
                                "WHERE tc.table_name = ? AND tc.constraint_type = 'PRIMARY KEY') pk ON c.column_name = pk.column_name " +
                                "WHERE c.table_schema = ? AND c.table_name = ? ORDER BY c.ordinal_position";
            case "SQLSERVER" -> "SELECT c.NAME AS COLUMN_NAME, t.NAME AS DATA_TYPE, c.IS_NULLABLE, dc.definition AS COLUMN_DEFAULT, " +
                                "ep.value AS COLUMN_COMMENT, c.max_length, c.precision, c.scale, c.column_id AS ORDINAL_POSITION, " +
                                "CASE WHEN ic.column_id IS NOT NULL THEN 'PRI' ELSE '' END AS column_key " +
                                "FROM sys.columns c " +
                                "JOIN sys.types t ON c.user_type_id = t.user_type_id " +
                                "LEFT JOIN sys.default_constraints dc ON c.default_object_id = dc.object_id " +
                                "LEFT JOIN sys.extended_properties ep ON ep.major_id = c.object_id AND ep.minor_id = c.column_id " +
                                "LEFT JOIN sys.indexes i ON i.object_id = c.object_id AND i.is_primary_key = 1 " +
                                "LEFT JOIN sys.index_columns ic ON ic.object_id = c.object_id AND ic.index_id = i.index_id AND ic.column_id = c.column_id " +
                                "WHERE c.object_id = OBJECT_ID(?)";
            default -> null;
        };

        if (sql == null) {
            return columns;
        }

        List<Map<String, Object>> result;
        if (conn.getConnectionType().equalsIgnoreCase("MYSQL")) {
            result = jdbcTemplate.queryForList(sql, conn.getDatabaseName(), tableName);
        } else if (conn.getConnectionType().equalsIgnoreCase("POSTGRESQL")) {
            String schemaParam = schema != null ? schema : (conn.getSchema() != null ? conn.getSchema() : "public");
            result = jdbcTemplate.queryForList(sql, tableName, schemaParam, tableName);
        } else if (conn.getConnectionType().equalsIgnoreCase("SQLSERVER")) {
            result = jdbcTemplate.queryForList(sql, tableName);
        } else {
            result = jdbcTemplate.queryForList(sql);
        }

        for (Map<String, Object> row : result) {
            ColumnInfoVo vo = new ColumnInfoVo();
            vo.setTableName(tableName);
            vo.setSchema(schema);
            vo.setColumnName(String.valueOf(row.get("COLUMN_NAME")));
            vo.setDataType(row.get("DATA_TYPE") != null ? String.valueOf(row.get("DATA_TYPE")) : "");
            vo.setIsNullable("YES".equalsIgnoreCase(String.valueOf(row.get("IS_NULLABLE"))) ? "YES" : "NO");
            vo.setColumnDefault(row.get("COLUMN_DEFAULT") != null ? String.valueOf(row.get("COLUMN_DEFAULT")) : null);
            vo.setColumnComment(row.get("COLUMN_COMMENT") != null ? String.valueOf(row.get("COLUMN_COMMENT")) : "");
            vo.setColumnKey(row.get("COLUMN_KEY") != null ? String.valueOf(row.get("COLUMN_KEY")) : "");
            vo.setPrimaryKey("PRI".equalsIgnoreCase(String.valueOf(row.get("COLUMN_KEY"))));
            if (row.get("CHARACTER_MAXIMUM_LENGTH") != null) {
                vo.setCharacterMaximumLength(toInteger(row.get("CHARACTER_MAXIMUM_LENGTH")));
            }
            if (row.get("NUMERIC_PRECISION") != null) {
                vo.setNumericPrecision(toInteger(row.get("NUMERIC_PRECISION")));
            }
            if (row.get("NUMERIC_SCALE") != null) {
                vo.setNumericScale(toInteger(row.get("NUMERIC_SCALE")));
            }
            if (row.get("ORDINAL_POSITION") != null) {
                vo.setOrdinalPosition(toInteger(row.get("ORDINAL_POSITION")));
            }
            columns.add(vo);
        }

        return columns;
    }

    @Override
    public List<Object> getIndexes(Long connectionId, String schema, String tableName) {
        DatabaseConnection conn = databaseConnService.getConnectionById(connectionId);
        if (conn == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        List<Object> indexes = new ArrayList<>();
        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        // 安全整改（F-3）：MYSQL / SQLSERVER 分支把 tableName 裸拼进 SQL 字符串，
        // 标识符无法用占位符参数化，必须先过 IdentifierValidator 白名单再转义。
        // validateExisting 而非 validate：这里是查询库里已存在的表（历史表名可能是保留字），
        // 只校验格式、不拦保留字；校验失败直接抛异常，绝不带病拼进 SQL。
        String safeTableName = IdentifierValidator.validateExisting(tableName, "表名");

        String sql = switch (conn.getConnectionType().toUpperCase()) {
            case "MYSQL" -> "SHOW INDEX FROM `" + safeTableName.replace("`", "") + "`";
            case "POSTGRESQL" -> "SELECT indexname, indexdef FROM pg_indexes WHERE tablename = ?";
            case "SQLSERVER" -> "EXEC sp_helpindex '" + safeTableName.replace("'", "") + "'";
            default -> null;
        };

        if (sql != null) {
            List<Map<String, Object>> result = "POSTGRESQL".equalsIgnoreCase(conn.getConnectionType())
                    ? jdbcTemplate.queryForList(sql, safeTableName)
                    : jdbcTemplate.queryForList(sql);
            indexes.addAll(result);
        }

        return indexes;
    }

    @Override
    public String getTableDDL(Long connectionId, String schema, String tableName) {
        DatabaseConnection conn = databaseConnService.getConnectionById(connectionId);
        if (conn == null) {
            throw new IllegalArgumentException("连接不存在");
        }

        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);
        String ddl = null;

        // 安全整改（F-3）：MYSQL 分支的 SHOW CREATE TABLE 裸拼 tableName，同 getIndexes，
        // 先过标识符白名单再拼接（反引号内容仍做一次剥离，纵深防御）。
        String safeTableName = IdentifierValidator.validateExisting(tableName, "表名");

        if ("MYSQL".equalsIgnoreCase(conn.getConnectionType())) {
            List<Map<String, Object>> result = jdbcTemplate.queryForList(
                    "SHOW CREATE TABLE `" + safeTableName.replace("`", "") + "`");
            if (!result.isEmpty()) {
                Map<String, Object> row = result.get(0);
                for (Object value : row.values()) {
                    if (value != null && value.toString().length() > tableName.length()) {
                        ddl = value.toString();
                        break;
                    }
                }
            }
        } else if ("POSTGRESQL".equalsIgnoreCase(conn.getConnectionType())) {
            // 20261013-chenweihua: PG 原来走 else 分支返回 null ⇒ 主库（就是 PG）
            // 完全拿不到 DDL，「查看建表语句」是个死功能。这里补上 PG 分支。
            String sch = schema != null && !schema.isBlank()
                    ? schema
                    : (conn.getSchema() != null && !conn.getSchema().isBlank()
                        ? conn.getSchema() : "public");
            ddl = postgresDdlGenerator.generate(jdbcTemplate, sch, tableName);
        }

        return ddl;
    }

    // ==================== SQL执行 ====================

    @Override
    @Transactional
    public SqlResultVo executeSql(SqlExecuteBo bo, Long userId, String userName, String ipAddress) {
        long startTime = System.currentTimeMillis();

        DatabaseConnection connection = databaseConnService.getConnectionById(bo.getConnectionId());
        if (connection == null) {
            return SqlResultVo.failure("连接不存在", 0L);
        }

        // 判断执行类型
        SqlExecuteBo.SqlExecuteType executeType = bo.getExecuteType() != null
                ? SqlExecuteBo.SqlExecuteType.valueOf(bo.getExecuteType())
                : SqlExecuteBo.SqlExecuteType.fromSql(bo.getSql());

        try {
            SqlResultVo result;
            if (bo.getReadOnly() || executeType == SqlExecuteBo.SqlExecuteType.QUERY) {
                // 校验只读
                SqlValidator.ValidationResult validation = sqlValidator.validateReadOnly(bo.getSql());
                if (!validation.passed()) {
                    return SqlResultVo.failure(validation.message(), System.currentTimeMillis() - startTime);
                }
                // 20261013-chenweihua: 透传分页参数（旧前端不传时由 service 兜默认值）
                result = executeQueryPaged(
                        bo.getConnectionId(), bo.getSql(),
                        bo.getPageNum() != null ? bo.getPageNum() : 1,
                        bo.getPageSize() != null ? bo.getPageSize()
                                : (bo.getMaxRows() != null ? bo.getMaxRows() : DEFAULT_PAGE_SIZE),
                        bo.getTimeoutSeconds(),
                        userId, userName, ipAddress);
            } else {
                result = executeUpdate(bo.getConnectionId(), bo.getSql(), userId, userName, ipAddress);
            }
            return result;
        } catch (Exception e) {
            log.error("SQL执行异常: {}", e.getMessage(), e);
            return SqlResultVo.failure(e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }

    @Override
    public SqlResultVo executeQuery(Long connectionId, String sql, int maxRows,
                                     Long userId, String userName, String ipAddress) {
        long startTime = System.currentTimeMillis();
        // 兼容旧调用方：maxRows 视为页大小，并夹在 [1, MAX_PAGE_SIZE] 内
        int pageSize = maxRows > 0 ? Math.min(maxRows, MAX_PAGE_SIZE) : DEFAULT_PAGE_SIZE;
        return executeQueryPaged(connectionId, sql, 1, pageSize, null, userId, userName, ipAddress);
    }

    @Override
    public SqlResultVo executeQueryPaged(Long connectionId, String sql, Integer pageNum, Integer pageSize,
                                         Integer timeoutSeconds,
                                         Long userId, String userName, String ipAddress) {
        long startTime = System.currentTimeMillis();

        DatabaseConnection connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            return SqlResultVo.failure("连接不存在", 0L);
        }

        // ==================== 20261013-chenweihua: 参数夹取（防前端传非法值） ====================
        // ⚠️ 必须用 Integer 接住再判空：形参已是 int，若前端不传就是 0，
        //    但方法内若误用 int 直接判 null 会编译不过；这里显式兜住全部非法值。
        int safePageNum = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int safePageSize = (pageSize == null || pageSize < 1) ? DEFAULT_PAGE_SIZE
                : Math.min(pageSize, MAX_PAGE_SIZE);

        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        try {
            // ==================== 20261013-chenweihua: 流式执行 ====================
            //
            // 🔴 原实现是 jdbcTemplate.queryForList(sql) 全量加载后才 subList 截断，
            //    对内存零保护 —— SELECT * FROM 百万行表 直接 OOM。
            //    改为裸 JDBC 游标 + setFetchSize + setMaxRows，只让驱动取需要的行。
            //
            // ⚠️ 注意：不能用 query() + RowCallbackHandler 的 ResultSetExtractor 写法，
            //    那样 setMaxRows 仍然要先缓冲。这里必须在 ResultSet 层面逐行读，
            //    并且**只把当前页的行放进 List**，前面的行读完即丢。
            String effectiveSql = applyRowLimitHint(sql);
            int offset = (safePageNum - 1) * safePageSize;

            // 🔴 20261013-chenweihua: 扫描上限要**多取 1 行**作「探测行」。
            //
            // 原写法是 offset + pageSize 刚好停在本页末尾，于是永远无法回答
            // 「后面还有没有」—— 只能靠猜，直接后果是 total 恒等于
            // offset+scanned：真实 10000 行第 1 页报 50（偏小，让人以为只有 1 页），
            // 10 行小结果集翻到第 2 页 rows=0 却报 60（虚高）。
            // 多读 1 行后，判据变成确定的事实而非猜测：
            //   读到 offset+pageSize+1 行 ⇒ 后面确实还有 ⇒ total 未知(-1)，truncated=true
            //   读不到           ⇒ 结果集已读完 ⇒ total = offset+scanned 精确
            // 代价只有 1 行，且这 1 行不进 rows（见 streamQuery）。
            long scanLimit = (long) offset + safePageSize + 1;
            boolean hardCapReached = scanLimit > MAX_RESULT_ROWS;
            int maxRowsForDriver = hardCapReached ? MAX_RESULT_ROWS : (int) scanLimit;

            QueryStreamResult stream = streamQuery(
                    jdbcTemplate, effectiveSql, offset, safePageSize, maxRowsForDriver,
                    timeoutSeconds, connection);

            long executeTime = System.currentTimeMillis() - startTime;

            // 保存执行日志
            saveExecuteLog(connection, sql, executeTime, null, stream.rows.size(), true, null,
                    userId, userName, ipAddress);

            return SqlResultVo.successQueryPaged(
                    stream.rows, stream.columns, executeTime,
                    stream.total, stream.truncated, stream.truncatedRows);

        } catch (Exception e) {
            long executeTime = System.currentTimeMillis() - startTime;

            // 🔴 20261013-chenweihua: 超时必须单独识别，且**不能只靠异常类型**
            //
            // 实测教训：这里用的是裸 JDBC Connection/PreparedStatement，不走 JdbcTemplate，
            // 所以 Spring 的 SQLExceptionTranslator 不会把它翻成 QueryTimeoutException，
            // 实测抛的是 org.postgresql.util.PSQLException:
            //     "ERROR: canceling statement due to statement timeout"
            // 若只 catch QueryTimeoutException，超时会掉进通用分支，
            // 用户看到的是生硬的英文 PG 原文。判据用 SQLState 而非类名：
            //   57014 = query_canceled（PG 标准，statement_timeout 触发）
            //   其他驱动（如 MySQL）也复用 57014，跨库通用。
            if (isQueryTimeout(e)) {
                log.warn("查询超时(上限 {} 行): {}", MAX_RESULT_ROWS, truncateForLog(sql));
                saveExecuteLog(connection, sql, executeTime, null, null, false,
                        "查询超时，请缩小结果集或添加 LIMIT 条件", userId, userName, ipAddress);
                return SqlResultVo.failure(
                        "查询超时，已终止执行。请添加 LIMIT 条件、缩小结果集，或只查询必要的列。", executeTime);
            }

            log.error("查询执行失败: {}", e.getMessage());
            saveExecuteLog(connection, sql, executeTime, null, null, false, e.getMessage(), userId, userName, ipAddress);
            return SqlResultVo.failure(e.getMessage(), executeTime);
        }
    }

    /**
     * 20261013-chenweihua: 沿 cause 链判断是否为查询超时
     *
     * <p>SQLState {@code 57014} 是 SQL 标准里的 {@code query_canceled}，
     * PostgreSQL 的 {@code statement_timeout} 与 MySQL 的
     * {@code MAX_EXECUTION_TIME} 触发时都返回它，跨库通用。</p>
     */
    private boolean isQueryTimeout(Throwable e) {
        Throwable cur = e;
        // 最多向上找 5 层，防止自引用的 cause 链导致死循环
        for (int depth = 0; cur != null && depth < 5; depth++) {
            if (cur instanceof java.sql.SQLTimeoutException) {
                return true;
            }
            if (cur instanceof QueryTimeoutException) {
                return true;
            }
            if (cur instanceof SQLException sqlEx
                    && "57014".equals(sqlEx.getSQLState())) {
                return true;
            }
            cur = cur.getCause() == cur ? null : cur.getCause();
        }
        return false;
    }

    /**
     * 20261013-chenweihua: 流式查询的中间产物
     *
     * <p>单独抽出来是因为 {@code executeQueryPaged} 已经太长，
     * 且这 4 个值需要在成功/失败两条路径上都可见。</p>
     *
     * <p>rows/columns 在构造时定型（final），total/truncated/truncatedRows
     * 在游标读完后才确定，故为可变。</p>
     */
    private static final class QueryStreamResult {

        /** 当前页数据行；构造时按页大小预分配，避免 ArrayList 反复扩容 */
        private final List<Map<String, Object>> rows;

        /** 列信息；构造时按页大小预分配 */
        private final List<SqlResultVo.ColumnInfo> columns = new ArrayList<>();

        /** 总行数；-1 表示无法确定 */
        private long total;

        /** 是否因触及硬上限而截断 */
        private boolean truncated;

        /** 被丢弃的行数；无法确定时为 -1 */
        private int truncatedRows;

        private QueryStreamResult(int pageSize) {
            this.rows = new ArrayList<>(Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE));
        }
    }

    /**
     * 20261013-chenweihua: 用 JDBC 游标流式读取指定页的数据
     *
     * <p>核心约束：<b>内存中只保留 [offset, offset+pageSize) 这一段</b>。
     * 通过 {@code setMaxRows(offset + pageSize)} 让驱动在服务端就停住，
     * 再用计数器丢掉前 offset 行。</p>
     *
     * <p>为什么不用 LIMIT/OFFSET 改写 SQL：SQL 可能含子查询、UNION、CTE、
     * 或以分号结尾的多语句，字符串改写极易出错；而 {@code setMaxRows}
     * 是驱动层的，与 SQL 文本无关，对任意 SELECT 都成立。</p>
     *
     * @param offset      跳过的行数（0 表示第一页）
     * @param pageSize    本页要取的行数
     * @param maxScanRows 驱动最多读取的行数（= offset + pageSize）
     */
    private QueryStreamResult streamQuery(JdbcTemplate jdbcTemplate, String sql,
                                         int offset, int pageSize, int maxScanRows,
                                         Integer timeoutSeconds, DatabaseConnection connection) throws SQLException {
        QueryStreamResult result = new QueryStreamResult(pageSize);
        result.total = -1L;

        // 超时：请求显式指定 > 连接配置 > 默认
        int timeout = timeoutSeconds != null && timeoutSeconds > 0
                ? timeoutSeconds
                : (connection.getQueryTimeout() != null && connection.getQueryTimeout() > 0
                    ? connection.getQueryTimeout() / 1000
                    : DEFAULT_QUERY_TIMEOUT / 1000);

        try (Connection conn = jdbcTemplate.getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     sql,
                     ResultSet.TYPE_FORWARD_ONLY,
                     ResultSet.CONCUR_READ_ONLY)) {

            ps.setFetchSize(FETCH_SIZE);
            ps.setMaxRows(maxScanRows);
            ps.setQueryTimeout(timeout);

            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int columnCount = meta.getColumnCount();

                List<SqlResultVo.ColumnInfo> columns = new ArrayList<>(columnCount);
                for (int i = 1; i <= columnCount; i++) {
                    SqlResultVo.ColumnInfo info = new SqlResultVo.ColumnInfo();
                    info.setName(meta.getColumnLabel(i));
                    info.setType(meta.getColumnTypeName(i));
                    info.setJdbcType(meta.getColumnTypeName(i));
                    info.setNullable(meta.isNullable(i) != ResultSetMetaData.columnNoNulls);
                    info.setPrecision(meta.getPrecision(i));
                    info.setScale(meta.getScale(i));
                    columns.add(info);
                }
                // 20261013-chenweihua: 先清空再装入 —— columns 是 final 引用但内容可增
                result.columns.clear();
                result.columns.addAll(columns);

                // 流式读取：只有落在本页区间的行才进内存
                int scanned = 0;
                while (rs.next()) {
                    if (scanned >= offset && result.rows.size() < pageSize) {
                        result.rows.add(readRow(rs, meta, columnCount));
                    }
                    scanned++;
                }

                // 🔴 20261013-chenweihua: total 语义必须诚实，不能报假总数。
                //
                // 判据是「有没有读到探测行」，这是事实而非猜测：
                //
                //  - 读到超过 (offset + pageSize) 行 ⇒ 后面确实还有数据。
                //    此时**真实总数无法在流式读取下得知**（驱动已在服务端停住，
                //    且不做 COUNT 全表统计），所以置 -1 并置 truncated=true ——
                //    宁可明确说「未知」，也不报一个看起来像总数的错数字。
                //  - 没读到 ⇔ 结果集已被读完 ⇒ scanned 就是**精确总数**。
                //
                //    🔴 注意是 scanned 本身，不是 offset + scanned。
                //    scanned 在上面的循环里每 next() 一次就 ++，它对
                //    **被 offset 跳过的那些行也计数**，因此它已经是「整个结果集
                //    的行数」，再加 offset 就重复累加了一次。
                //    实测：10000 行取末页（offset=9950、pageSize=50），
                //    offset+scanned 会报 19950（真实 10000），从 offset=0 的
                //    首页看不出来 —— 只有翻到后面才暴露。
                //
                // 为什么不能像旧代码那样用 maxScanRows >= MAX_RESULT_ROWS 判断：
                // 那个条件只在撞到 5 万硬上限时才成立，而绝大多数分页查询
                // 根本到不了 5 万 —— 于是走了 else 分支，把「本页累计行数」
                // 当成总数报出去，偏小和虚高两种情况都会出现。
                int wantedEnd = offset + pageSize;
                if (scanned > wantedEnd) {
                    // 探测行存在 ⇒ 还有下一页
                    result.total = -1L;
                    result.truncated = true;
                    result.truncatedRows = -1; // 确切行数未知
                } else if (scanned >= maxScanRows && maxScanRows >= MAX_RESULT_ROWS) {
                    // 撞到 5 万硬上限：同样是「还有，但不知道多少」
                    result.total = -1L;
                    result.truncated = true;
                    result.truncatedRows = -1;
                } else {
                    // 已读完结果集 ⇒ scanned 就是精确总数。
                    // 🔴 不加 offset：scanned 对跳过的行也计数，见上方注释。
                    result.total = scanned;
                }
            }
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 判断本次读取是否被硬上限截断
     *
     * <p>判据：驱动已返回 {@code maxScanRows} 行（说明可能还有更多），
     * 且 {@code maxScanRows} 是被 MAX_RESULT_ROWS 夹住的（不是自然读完）。</p>
     */
    private boolean hardLimitReached(int scanned, int maxScanRows, int offset, int pageSize) {
        // 自然读完（scanned < maxScanRows）⇒ 没有截断
        if (scanned < maxScanRows) {
            return false;
        }
        // 恰好读完且没到硬上限 ⇒ 没截断
        return maxScanRows >= MAX_RESULT_ROWS && offset + pageSize >= MAX_RESULT_ROWS;
    }

    /**
     * 20261013-chenweihua: 把当前 ResultSet 行读成 Map，单元格超长则截断
     *
     * <p>列名重复时（{@code SELECT a.id, b.id FROM ...}）用 {@code 列名_序号} 兜底，
     * 否则后一列会静默覆盖前一列，用户看不到数据。</p>
     */
    private Map<String, Object> readRow(ResultSet rs, ResultSetMetaData meta, int columnCount)
            throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>(columnCount * 2);
        for (int i = 1; i <= columnCount; i++) {
            String label = meta.getColumnLabel(i);
            if (label == null || label.isEmpty()) {
                label = "col_" + i;
            }
            if (row.containsKey(label)) {
                label = label + "_" + i;
            }
            row.put(label, truncateCell(rs.getObject(i)));
        }
        return row;
    }

    /**
     * 20261013-chenweihua: 单元格值长度保护
     *
     * <p>超长时返回 {@code 前 8192 字符 + 截断标记}。不抛异常 —— 运维查数据时
     * 看到截断标记比看到报错有用。</p>
     */
    private Object truncateCell(Object value) {
        if (!(value instanceof String s)) {
            return value;
        }
        if (s.length() <= MAX_CELL_LENGTH) {
            return s;
        }
        int omitted = s.length() - MAX_CELL_LENGTH;
        return s.substring(0, MAX_CELL_LENGTH) + "…(已截断 " + omitted + " 字符)";
    }

    /**
     * 20261013-chenweihua: 给 SELECT 追加服务端行数限制提示
     *
     * <p><b>关键：这里绝不改写 SQL。</b> 试图字符串拼接 LIMIT 会踩一堆坑
     * （已有 LIMIT / 末尾分号 / UNION / CTE / 注释结尾）。
     * 真正的保护由 {@code setMaxRows} 在驱动层完成，本方法只做两件安全的事：</p>
     * <ol>
     *   <li>剥掉末尾分号与空白 —— 部分驱动对尾部分号敏感</li>
     *   <li>什么都不追加，靠 {@link #MAX_RESULT_ROWS} + {@code setMaxRows} 兜住</li>
     * </ol>
     */
    private String applyRowLimitHint(String sql) {
        String trimmed = sql.trim();
        while (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    /**
     * 20261013-chenweihua: 日志里不打印超长 SQL，避免刷爆日志文件
     */
    private String truncateForLog(String sql) {
        if (sql == null) {
            return "";
        }
        return sql.length() <= 200 ? sql : sql.substring(0, 200) + "…";
    }

    @Override
    public SqlResultVo executeUpdate(Long connectionId, String sql,
                                      Long userId, String userName, String ipAddress) {
        long startTime = System.currentTimeMillis();

        DatabaseConnection connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            return SqlResultVo.failure("连接不存在", 0L);
        }

        // 校验SQL
        SqlValidator.ValidationResult validation = sqlValidator.validate(sql, true, true, false);
        if (!validation.passed()) {
            return SqlResultVo.failure(validation.message(), 0L);
        }

        // ==================== 20261013-chenweihua: 动态表单表 DDL 保护 ====================
        //
        // 🔴 必须在真正执行前拦截，且**在服务层而不是只靠前端禁用按钮**：
        //    SQL 工作台是用户直接写 ALTER TABLE … DROP COLUMN 的入口，
        //    绕过 F2.3 的表对象管理接口同样会让元数据与物理列漂移。
        //    校验失败按普通失败返回（不抛异常），与本方法既有的失败语义保持一致。
        try {
            dynamicTableGuard.assertNoDdlOnDynamicFormTables(sql);
        } catch (org.flowengine.common.core.exception.ServiceException e) {
            long elapsed = System.currentTimeMillis() - startTime;
            saveExecuteLog(connection, sql, elapsed, null, null, false, e.getMessage(),
                    userId, userName, ipAddress);
            return SqlResultVo.failure(e.getMessage(), elapsed);
        }

        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        try {
            // 设置语句超时
            int queryTimeout = connection.getQueryTimeout() != null ? connection.getQueryTimeout() / 1000 : 30;
            jdbcTemplate.setQueryTimeout(queryTimeout);

            // 执行更新
            int affectedRows = jdbcTemplate.update(sql);
            long executeTime = System.currentTimeMillis() - startTime;

            // 保存执行日志
            saveExecuteLog(connection, sql, executeTime, affectedRows, null, true, null, userId, userName, ipAddress);

            String sqlType = sqlValidator.getSqlType(sql);
            return SqlResultVo.successUpdate(sqlType, affectedRows, executeTime);

        } catch (Exception e) {
            long executeTime = System.currentTimeMillis() - startTime;
            log.error("更新执行失败: {}", e.getMessage());

            // 保存失败日志
            saveExecuteLog(connection, sql, executeTime, null, null, false, e.getMessage(), userId, userName, ipAddress);

            return SqlResultVo.failure(e.getMessage(), executeTime);
        }
    }

    @Override
    public SqlResultVo executeExplain(Long connectionId, String sql) {
        long startTime = System.currentTimeMillis();

        DatabaseConnection connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            return SqlResultVo.failure("连接不存在", 0L);
        }

        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        // 安全整改（F-1）：EXPLAIN 前强制只读校验。
        // 原实现把用户 SQL 裸拼进 "EXPLAIN " + sql 直接执行，绕过 SqlValidator：
        // PostgreSQL 驱动允许多语句，注入 "…; DELETE FROM …" 即可借 EXPLAIN 通道执行写操作，
        // 且该路径不写执行日志（无审计）。与 /query、/query/paged、/csv 导出统一口径。
        SqlValidator.ValidationResult readOnly = sqlValidator.validateReadOnly(sql);
        if (!readOnly.passed()) {
            return SqlResultVo.failure(readOnly.message(), System.currentTimeMillis() - startTime);
        }

        // 构建EXPLAIN SQL
        String explainSql = switch (connection.getConnectionType().toUpperCase()) {
            case "MYSQL", "POSTGRESQL" -> "EXPLAIN " + sql;
            case "SQLSERVER" -> "SET SHOWPLAN_TEXT ON; " + sql;
            default -> "EXPLAIN " + sql;
        };

        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(explainSql);
            long executeTime = System.currentTimeMillis() - startTime;

            return SqlResultVo.successQuery(rows, extractColumns(rows), executeTime);
        } catch (Exception e) {
            return SqlResultVo.failure(e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }

    @Override
    public String formatSql(String sql) {
        if (StrUtil.isBlank(sql)) {
            return sql;
        }

        // 简单的SQL格式化
        String formatted = sql.trim()
                // 大写关键字
                .replaceAll("(?i)\\bSELECT\\b", "SELECT")
                .replaceAll("(?i)\\bFROM\\b", "\nFROM")
                .replaceAll("(?i)\\bWHERE\\b", "\nWHERE")
                .replaceAll("(?i)\\bAND\\b", "\n  AND")
                .replaceAll("(?i)\\bOR\\b", "\n  OR")
                .replaceAll("(?i)\\bJOIN\\b", "\nJOIN")
                .replaceAll("(?i)\\bLEFT JOIN\\b", "\nLEFT JOIN")
                .replaceAll("(?i)\\bRIGHT JOIN\\b", "\nRIGHT JOIN")
                .replaceAll("(?i)\\bINNER JOIN\\b", "\nINNER JOIN")
                .replaceAll("(?i)\\bON\\b", " ON")
                .replaceAll("(?i)\\bORDER BY\\b", "\nORDER BY")
                .replaceAll("(?i)\\bGROUP BY\\b", "\nGROUP BY")
                .replaceAll("(?i)\\bHAVING\\b", "\nHAVING")
                .replaceAll("(?i)\\bLIMIT\\b", "\nLIMIT")
                .replaceAll("(?i)\\bINSERT INTO\\b", "INSERT INTO")
                .replaceAll("(?i)\\bVALUES\\b", "\nVALUES")
                .replaceAll("(?i)\\bUPDATE\\b", "UPDATE")
                .replaceAll("(?i)\\bSET\\b", "\nSET")
                .replaceAll("(?i)\\bDELETE FROM\\b", "DELETE FROM");

        return formatted;
    }

    // ==================== 历史记录 ====================

    @Override
    public List<SqlExecuteLog> getHistory(Long connectionId, Integer limit) {
        return sqlLogService.getByConnectionId(connectionId, limit != null ? limit : 50);
    }

    @Override
    public List<SqlExecuteLog> getHistoryByUser(Long userId, Integer limit) {
        return sqlLogService.getByUserId(userId, limit != null ? limit : 50);
    }

    @Override
    public List<SqlExecuteLog> getRecentHistory(Integer limit) {
        return sqlLogService.getRecent(limit != null ? limit : 50);
    }

    // ==================== 私有方法 ====================

    /**
     * 创建JdbcTemplate
     */
    private JdbcTemplate createJdbcTemplate(Long connectionId) {
        DatabaseConnection connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            throw new IllegalArgumentException("连接不存在: " + connectionId);
        }

        String dsKey = "db_conn_" + connectionId;
        DataSource dataSource = dataSourceRegistry.getOrCreateDataSource(
                dsKey,
                connection.getJdbcUrl(),
                connection.getUsername(),
                passwordEncryptor.decrypt(connection.getPassword()),
                getDriverClassName(connection.getConnectionType()),
                connection.getMaxPoolSize() != null ? connection.getMaxPoolSize() : 10,
                connection.getConnectionTimeout() != null ? connection.getConnectionTimeout() : 30000,
                connection.getQueryTimeout() != null ? connection.getQueryTimeout() : 30000
        );

        // 20261123-chenweihua：SQL 工作台直接改外部库，绕过 MyBatis 插件链，故走受演示模式守卫的实例
        return org.flowengine.common.mybatis.demo.DemoModeJdbcTemplate.wrap(dataSource);
    }

    /**
     * 保存执行日志
     */
    private void saveExecuteLog(DatabaseConnection connection, String sql, long executeTime,
                                Integer affectedRows, Integer resultRows, boolean success,
                                String errorMessage, Long userId, String userName, String ipAddress) {
        try {
            SqlExecuteLog log = success
                    ? SqlExecuteLog.createSuccess(connection.getId(), connection.getConnectionName(),
                            sql, executeTime, affectedRows, resultRows, userId, userName, ipAddress)
                    : SqlExecuteLog.createFailure(connection.getId(), connection.getConnectionName(),
                            sql, executeTime, errorMessage, userId, userName, ipAddress);

            sqlLogService.saveLog(log);
        } catch (Exception e) {
            SqlEditorServiceImpl.log.error("保存SQL执行日志失败: {}", e.getMessage());
        }
    }

    /**
     * 提取列信息
     */
    private List<SqlResultVo.ColumnInfo> extractColumns(List<Map<String, Object>> rows) {
        List<SqlResultVo.ColumnInfo> columns = new ArrayList<>();
        if (rows.isEmpty()) {
            return columns;
        }

        Map<String, Object> firstRow = rows.get(0);
        for (Map.Entry<String, Object> entry : firstRow.entrySet()) {
            SqlResultVo.ColumnInfo col = new SqlResultVo.ColumnInfo();
            col.setName(entry.getKey());
            if (entry.getValue() != null) {
                col.setType(entry.getValue().getClass().getSimpleName());
                col.setJdbcType(entry.getValue().getClass().getName());
            }
            columns.add(col);
        }

        return columns;
    }

    /**
     * 获取驱动类名
     */
    private String getDriverClassName(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toUpperCase()) {
            case "MYSQL" -> "com.mysql.cj.jdbc.Driver";
            case "POSTGRESQL" -> "org.postgresql.Driver";
            case "ORACLE" -> "oracle.jdbc.OracleDriver";
            case "SQLSERVER" -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            default -> "org.postgresql.Driver";
        };
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long) return (Long) value;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer toInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
