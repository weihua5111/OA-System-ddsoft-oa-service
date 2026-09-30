package org.flowengine.database.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * SQL白名单校验器
 *
 * <p>基于系统表的白名单机制，只允许对特定系统表进行只读操作，
 * 防止用户误操作导致系统数据损坏。
 *
 * @author 陈伟华
 */
@Slf4j
@Component
public class WhitelistChecker {

    // ==================== 白名单配置 ====================

    /** MySQL系统表白名单 */
    private static final Set<String> MYSQL_WHITELIST = new HashSet<>(Arrays.asList(
            "information_schema",
            "mysql",
            "performance_schema",
            "sys",
            "information_schema.tables",
            "information_schema.columns",
            "information_schema.statistics",
            "information_schema.key_column_usage",
            "information_schema.table_constraints",
            "information_schema.views",
            "information_schema.triggers",
            "information_schema.routines",
            "information_schema.events"
    ));

    /** PostgreSQL系统表白名单 */
    private static final Set<String> POSTGRESQL_WHITELIST = new HashSet<>(Arrays.asList(
            "pg_catalog",
            "information_schema",
            "pg_catalog.pg_class",
            "pg_catalog.pg_attribute",
            "pg_catalog.pg_namespace",
            "pg_catalog.pg_index",
            "pg_catalog.pg_constraints",
            "pg_catalog.pg_tables",
            "pg_catalog.pg_views",
            "pg_catalog.pg_matviews",
            "pg_catalog.pg_stat_activity",
            "pg_catalog.pg_roles",
            "pg_catalog.pg_user"
    ));

    /** Oracle系统表白名单 */
    private static final Set<String> ORACLE_WHITELIST = new HashSet<>(Arrays.asList(
            "sys",
            "system",
            "dba_",
            "all_",
            "user_",
            "v$",
            "gv$",
            "dba_tables",
            "dba_columns",
            "dba_indexes",
            "dba_constraints",
            "dba_views",
            "all_tables",
            "all_columns",
            "user_tables",
            "user_views"
    ));

    /** SQLServer系统表白名单 */
    private static final Set<String> SQLSERVER_WHITELIST = new HashSet<>(Arrays.asList(
            "sys",
            "INFORMATION_SCHEMA",
            "sys.tables",
            "sys.columns",
            "sys.indexes",
            "sys.key_constraints",
            "sys.views",
            "sys.procedures",
            "sys.foreign_keys",
            "sys.triggers"
    ));

    // ==================== 白名单校验方法 ====================

    /**
     * 检查表名是否在白名单内
     *
     * @param tableName      表名（可包含schema）
     * @param connectionType 连接类型
     * @return 是否在白名单内
     */
    public boolean isWhitelisted(String tableName, String connectionType) {
        if (tableName == null || tableName.isBlank()) {
            return false;
        }

        String normalizedTable = normalizeTableName(tableName);
        // 安全加固（Semgrep IMPROPER_UNICODE）：白名单比对统一按 Locale.ROOT 归一化。
        // 默认 locale 在 tr/az 区域下 i 与 I 转换结果不同，会让白名单比对结果随运行环境漂移。
        String upperTable = normalizedTable.toUpperCase(Locale.ROOT);

        Set<String> whitelist = getWhitelist(connectionType);
        if (whitelist == null) {
            return false;
        }

        // 精确匹配
        if (whitelist.contains(upperTable)) {
            return true;
        }

        // 前缀匹配（用于通配符场景）
        for (String pattern : whitelist) {
            if (pattern.endsWith("_") && upperTable.startsWith(pattern)) {
                return true;
            }
            if (pattern.endsWith("$") && upperTable.startsWith(pattern.substring(0, pattern.length() - 1))) {
                return true;
            }
        }

        return false;
    }

    /**
     * 检查表名是否为系统表
     *
     * @param tableName      表名
     * @param connectionType 连接类型
     * @return 是否为系统表
     */
    public boolean isSystemTable(String tableName, String connectionType) {
        if (tableName == null || tableName.isBlank()) {
            return false;
        }

        String normalizedTable = normalizeTableName(tableName);
        String upperTable = normalizedTable.toUpperCase(Locale.ROOT);

        return switch (connectionType.toUpperCase(Locale.ROOT)) {
            case "MYSQL" -> upperTable.equals("MYSQL") ||
                           upperTable.equals("INFORMATION_SCHEMA") ||
                           upperTable.equals("PERFORMANCE_SCHEMA") ||
                           upperTable.equals("SYS") ||
                           upperTable.startsWith("INFORMATION_SCHEMA.");
            case "POSTGRESQL" -> upperTable.equals("PG_CATALOG") ||
                                upperTable.equals("INFORMATION_SCHEMA") ||
                                upperTable.startsWith("PG_CATALOG.");
            case "ORACLE" -> upperTable.equals("SYS") ||
                           upperTable.equals("SYSTEM") ||
                           upperTable.startsWith("DBA_") ||
                           upperTable.startsWith("ALL_") ||
                           upperTable.startsWith("USER_") ||
                           upperTable.startsWith("V$") ||
                           upperTable.startsWith("GV$");
            case "SQLSERVER" -> upperTable.equals("SYS") ||
                              upperTable.startsWith("INFORMATION_SCHEMA.");
            default -> false;
        };
    }

    /**
     * 检查SQL是否只访问白名单表
     *
     * @param sql            SQL语句
     * @param connectionType 连接类型
     * @return 是否只访问白名单
     */
    public boolean onlyAccessWhitelist(String sql, String connectionType) {
        if (sql == null || sql.isBlank()) {
            return false;
        }

        String upperSql = sql.toUpperCase(Locale.ROOT);

        // 提取FROM和JOIN后面的表名
        Set<String> accessedTables = extractTableNames(upperSql);

        // 检查是否所有表都在白名单内
        for (String table : accessedTables) {
            if (!isWhitelisted(table, connectionType)) {
                return false;
            }
        }

        return !accessedTables.isEmpty();
    }

    /**
     * 获取指定连接类型的白名单
     */
    private Set<String> getWhitelist(String connectionType) {
        if (connectionType == null) {
            return null;
        }

        return switch (connectionType.toUpperCase(Locale.ROOT)) {
            case "MYSQL" -> MYSQL_WHITELIST;
            case "POSTGRESQL" -> POSTGRESQL_WHITELIST;
            case "ORACLE" -> ORACLE_WHITELIST;
            case "SQLSERVER" -> SQLSERVER_WHITELIST;
            default -> null;
        };
    }

    /**
     * 规范化表名（移除空格、转小写等）
     */
    private String normalizeTableName(String tableName) {
        String normalized = tableName.trim();
        // 移除反引号或双引号
        normalized = normalized.replace("`", "").replace("\"", "");
        return normalized;
    }

    /**
     * 从SQL中提取表名
     */
    private Set<String> extractTableNames(String sql) {
        Set<String> tables = new HashSet<>();

        // 提取 FROM 子句后的表名
        extractFromTables(sql, tables);

        // 提取 JOIN 子句后的表名
        extractJoinTables(sql, tables);

        return tables;
    }

    /**
     * 从FROM子句提取表名
     */
    private void extractFromTables(String sql, Set<String> tables) {
        // 简单的正则提取，实际使用时可能需要更复杂的解析
        java.util.regex.Pattern fromPattern = java.util.regex.Pattern.compile(
                "(?i)FROM\\s+([\\w.]+)(?:\\s|,)", java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher matcher = fromPattern.matcher(sql);
        while (matcher.find()) {
            tables.add(matcher.group(1).trim());
        }
    }

    /**
     * 从JOIN子句提取表名
     */
    private void extractJoinTables(String sql, Set<String> tables) {
        java.util.regex.Pattern joinPattern = java.util.regex.Pattern.compile(
                "(?i)JOIN\\s+([\\w.]+)", java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher matcher = joinPattern.matcher(sql);
        while (matcher.find()) {
            tables.add(matcher.group(1).trim());
        }
    }
}
