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
import org.flowengine.database.security.SqlValidator;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.database.service.ISqlEditorService;
import org.flowengine.database.service.ISqlLogService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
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

    // 默认超时时间(毫秒)
    private static final int DEFAULT_QUERY_TIMEOUT = 30000;
    // 默认最大返回行数
    private static final int DEFAULT_MAX_ROWS = 1000;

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

        String sql = switch (conn.getConnectionType().toUpperCase()) {
            case "MYSQL" -> "SHOW INDEX FROM `" + tableName + "`";
            case "POSTGRESQL" -> "SELECT indexname, indexdef FROM pg_indexes WHERE tablename = ?";
            case "SQLSERVER" -> "EXEC sp_helpindex '" + tableName + "'";
            default -> null;
        };

        if (sql != null) {
            List<Map<String, Object>> result = jdbcTemplate.queryForList(sql);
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

        if ("MYSQL".equalsIgnoreCase(conn.getConnectionType())) {
            List<Map<String, Object>> result = jdbcTemplate.queryForList("SHOW CREATE TABLE `" + tableName + "`");
            if (!result.isEmpty()) {
                Map<String, Object> row = result.get(0);
                for (Object value : row.values()) {
                    if (value != null && value.toString().length() > tableName.length()) {
                        ddl = value.toString();
                        break;
                    }
                }
            }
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
                result = executeQuery(bo.getConnectionId(), bo.getSql(), bo.getMaxRows() != null ? bo.getMaxRows() : DEFAULT_MAX_ROWS,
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
        int actualMaxRows = maxRows > 0 ? maxRows : DEFAULT_MAX_ROWS;

        DatabaseConnection connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            return SqlResultVo.failure("连接不存在", 0L);
        }

        JdbcTemplate jdbcTemplate = createJdbcTemplate(connectionId);

        try {
            // 设置查询超时
            int queryTimeout = connection.getQueryTimeout() != null ? connection.getQueryTimeout() / 1000 : 30;
            jdbcTemplate.setQueryTimeout(queryTimeout);

            // 执行查询
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);

            // 限制返回行数
            if (rows.size() > actualMaxRows) {
                rows = rows.subList(0, actualMaxRows);
            }

            // 提取列信息
            List<SqlResultVo.ColumnInfo> columns = extractColumns(rows);

            long executeTime = System.currentTimeMillis() - startTime;

            // 保存执行日志
            saveExecuteLog(connection, sql, executeTime, null, rows.size(), true, null, userId, userName, ipAddress);

            return SqlResultVo.successQuery(rows, columns, executeTime);

        } catch (Exception e) {
            long executeTime = System.currentTimeMillis() - startTime;
            log.error("查询执行失败: {}", e.getMessage());

            // 保存失败日志
            saveExecuteLog(connection, sql, executeTime, null, null, false, e.getMessage(), userId, userName, ipAddress);

            return SqlResultVo.failure(e.getMessage(), executeTime);
        }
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

        return new JdbcTemplate(dataSource);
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
