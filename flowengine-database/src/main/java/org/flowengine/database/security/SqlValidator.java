package org.flowengine.database.security;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL安全校验器
 *
 * <p>提供SQL注入检测、危险SQL拦截、性能保护等功能。
 * 确保SQL执行的绝对安全，防止数据泄露和数据库破坏。
 *
 * @author 陈伟华
 */
@Slf4j
@Component
public class SqlValidator {

    /**
     * 是否放行破坏性 DDL。默认关闭：删表删列不可逆，放通前需要运维显式确认。
     */
    @org.springframework.beans.factory.annotation.Value("${database.sql.allow-destructive-ddl:false}")
    private boolean allowDestructiveDdl;

    /**
     * 破坏性 DDL 处于放通状态时打印告警，让「谁在什么时候打开了高危开关」有据可查。
     */
    @jakarta.annotation.PostConstruct
    public void warnIfDestructiveDdlEnabled() {
        if (allowDestructiveDdl) {
            log.warn("[安全告警] database.sql.allow-destructive-ddl=true，SQL 编辑器允许执行 DROP 表/删除列等不可逆操作，"
                + "维护结束后请立即关闭。");
        }
    }

    // ==================== 危险SQL模式 ====================

    /** 禁止的数据库操作 */
    private static final List<Pattern> DANGEROUS_PATTERNS = new ArrayList<>();

    /**
     * 破坏性 DDL：删表、删索引视图、删列等不可逆操作。
     * 与 DANGEROUS_PATTERNS 分开管理，是因为这类语句对 DBA 属于正常维护动作，
     * 一刀切禁止反而会逼人绕过；这里默认拒绝，确需维护时由运维显式开启开关。
     */
    private static final List<Pattern> DESTRUCTIVE_DDL_PATTERNS = new ArrayList<>();

    /** 注入检测模式 */
    private static final List<Pattern> INJECTION_PATTERNS = new ArrayList<>();

    /** SQL注入关键字 */
    private static final String[] SQL_INJECTION_KEYWORDS = {
            "UNION", "EXEC", "EXECUTE", "SCRIPT", "JAVASCRIPT",
            "VBSCRIPT", "ONERROR", "ONLOAD"
    };

    static {
        // 危险SQL模式
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bDROP\\s+(DATABASE|SCHEMA)\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bTRUNCATE\\s+(TABLE\\s+)?\\w+\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bGRANT\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bREVOKE\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bCREATE\\s+(USER|ROLE)\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bALTER\\s+(USER|ROLE)\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bDROP\\s+(USER|ROLE)\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bSHUTDOWN\\b", Pattern.CASE_INSENSITIVE));
        DANGEROUS_PATTERNS.add(Pattern.compile(
                "(?i)\\bKILL\\b", Pattern.CASE_INSENSITIVE));

        // 破坏性DDL模式：DANGEROUS_PATTERNS 已封 DROP DATABASE 与 TRUNCATE，
        // 但 DROP TABLE / 删列 同样不可逆却长期放通，属于同一策略下的遗漏
        DESTRUCTIVE_DDL_PATTERNS.add(Pattern.compile(
                "(?i)\\bDROP\\s+(TABLE|INDEX|VIEW|MATERIALIZED\\s+VIEW|TRIGGER|PROCEDURE|FUNCTION|SEQUENCE|SYNONYM|TYPE)\\b",
                Pattern.CASE_INSENSITIVE));
        DESTRUCTIVE_DDL_PATTERNS.add(Pattern.compile(
                "(?i)\\bALTER\\s+TABLE\\b[\\s\\S]*?\\bDROP\\s+(COLUMN|CONSTRAINT|PRIMARY\\s+KEY|FOREIGN\\s+KEY)\\b",
                Pattern.CASE_INSENSITIVE));

        // 注入检测模式
        INJECTION_PATTERNS.add(Pattern.compile(
                "(?i)--.*$", Pattern.MULTILINE));
        INJECTION_PATTERNS.add(Pattern.compile(
                "(?i)/\\*.*?\\*/", Pattern.DOTALL));
        INJECTION_PATTERNS.add(Pattern.compile(
                "(?i)\\bOR\\s+1\\s*=\\s*1\\b", Pattern.CASE_INSENSITIVE));
        INJECTION_PATTERNS.add(Pattern.compile(
                "(?i)\\bAND\\s+1\\s*=\\s*1\\b", Pattern.CASE_INSENSITIVE));
        INJECTION_PATTERNS.add(Pattern.compile(
                "(?i)\\bOR\\s+'\\w+'\\s*=\\s*'\\w+'\\b", Pattern.CASE_INSENSITIVE));
        INJECTION_PATTERNS.add(Pattern.compile(
                "(?i)UNION\\s+(ALL\\s+)?SELECT", Pattern.CASE_INSENSITIVE));
    }

    // ==================== 校验结果 ====================

    /**
     * 校验结果
     */
    public record ValidationResult(boolean passed, String message) {
        public static ValidationResult pass() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult fail(String message) {
            return new ValidationResult(false, message);
        }
    }

    // ==================== 核心校验方法 ====================

    /**
     * 完整SQL校验
     *
     * @param sql           SQL语句
     * @param allowDml      是否允许DML操作
     * @param allowDdl      是否允许DDL操作
     * @param allowMultiStatement 是否允许多语句
     * @return 校验结果
     */
    public ValidationResult validate(String sql, boolean allowDml, boolean allowDdl, boolean allowMultiStatement) {
        if (StrUtil.isBlank(sql)) {
            return ValidationResult.fail("SQL语句不能为空");
        }

        String trimmedSql = sql.trim();

        // 1. 检测多语句执行
        if (!allowMultiStatement && containsMultipleStatements(trimmedSql)) {
            return ValidationResult.fail("禁止执行多语句");
        }

        // 2. 检测注释绕过
        if (containsCommentInjection(trimmedSql)) {
            return ValidationResult.fail("禁止使用SQL注释绕过安全检查");
        }

        // 3. 检测危险SQL
        ValidationResult dangerousResult = checkDangerousSql(trimmedSql);
        if (!dangerousResult.passed()) {
            return dangerousResult;
        }

        // 4. 检测SQL注入
        ValidationResult injectionResult = checkSqlInjection(trimmedSql);
        if (!injectionResult.passed()) {
            return injectionResult;
        }

        // 5. 检测DELETE无WHERE
        if (containsDeleteWithoutWhere(trimmedSql)) {
            return ValidationResult.fail("DELETE语句必须包含WHERE条件");
        }

        // 6. 检测UPDATE无WHERE
        if (containsUpdateWithoutWhere(trimmedSql)) {
            return ValidationResult.fail("UPDATE语句必须包含WHERE条件");
        }

        // 7. 根据SQL类型校验
        // 安全加固（Semgrep IMPROPER_UNICODE）：关键字比对统一按 Locale.ROOT 归一化。
        // 默认 locale 在 tr/az 区域下 i→İ，含 i 的关键字（如 INTO、DISTINCT）会匹配不上，导致校验被绕过。
        String upperSql = trimmedSql.toUpperCase(Locale.ROOT);
        if (upperSql.startsWith("SELECT")) {
            // SELECT语句通过
        } else if (upperSql.startsWith("INSERT") || upperSql.startsWith("UPDATE") ||
                   upperSql.startsWith("DELETE")) {
            if (!allowDml) {
                return ValidationResult.fail("不允许执行DML操作(INSERT/UPDATE/DELETE)");
            }
        } else if (isDdl(upperSql)) {
            if (!allowDdl) {
                return ValidationResult.fail("不允许执行DDL操作(CREATE/ALTER/DROP)");
            }
        }

        return ValidationResult.pass();
    }

    /**
     * 校验只读SQL（仅允许SELECT）
     *
     * @param sql SQL语句
     * @return 校验结果
     */
    public ValidationResult validateReadOnly(String sql) {
        if (StrUtil.isBlank(sql)) {
            return ValidationResult.fail("SQL语句不能为空");
        }

        String trimmedSql = sql.trim();
        String upperSql = trimmedSql.toUpperCase(Locale.ROOT);

        // 检测多语句
        if (containsMultipleStatements(trimmedSql)) {
            return ValidationResult.fail("禁止执行多语句");
        }

        // 检测注释
        if (containsCommentInjection(trimmedSql)) {
            return ValidationResult.fail("禁止使用SQL注释绕过安全检查");
        }

        // 检测危险SQL
        ValidationResult dangerousResult = checkDangerousSql(trimmedSql);
        if (!dangerousResult.passed()) {
            return dangerousResult;
        }

        // 检测SQL注入
        ValidationResult injectionResult = checkSqlInjection(trimmedSql);
        if (!injectionResult.passed()) {
            return injectionResult;
        }

        // 必须为SELECT
        if (!upperSql.startsWith("SELECT")) {
            return ValidationResult.fail("只读模式只允许执行SELECT查询");
        }

        return ValidationResult.pass();
    }

    /**
     * 校验SQL是否只读
     *
     * @param sql SQL语句
     * @return 是否只读
     */
    public boolean isReadOnly(String sql) {
        if (StrUtil.isBlank(sql)) {
            return true;
        }
        String upperSql = sql.trim().toUpperCase(Locale.ROOT);
        return upperSql.startsWith("SELECT") && !upperSql.contains("INTO");
    }

    /**
     * 获取SQL类型
     *
     * @param sql SQL语句
     * @return SQL类型: SELECT, INSERT, UPDATE, DELETE, DDL, OTHER
     */
    public String getSqlType(String sql) {
        if (StrUtil.isBlank(sql)) {
            return "OTHER";
        }
        String upperSql = sql.trim().toUpperCase(Locale.ROOT);
        if (upperSql.startsWith("SELECT")) {
            return "SELECT";
        } else if (upperSql.startsWith("INSERT")) {
            return "INSERT";
        } else if (upperSql.startsWith("UPDATE")) {
            return "UPDATE";
        } else if (upperSql.startsWith("DELETE")) {
            return "DELETE";
        } else if (isDdl(upperSql)) {
            return "DDL";
        }
        return "OTHER";
    }

    // ==================== 私有校验方法 ====================

    /**
     * 检测多语句
     */
    private boolean containsMultipleStatements(String sql) {
        // 移除注释后再检测
        String cleanedSql = removeComments(sql);
        // 检测分号分隔的多语句（但允许末尾有分号）
        int semicolonCount = 0;
        for (int i = 0; i < cleanedSql.length() - 1; i++) {
            if (cleanedSql.charAt(i) == ';' && cleanedSql.charAt(i + 1) != '\'') {
                semicolonCount++;
            }
        }
        return semicolonCount > 0;
    }

    /**
     * 检测注释注入
     */
    private boolean containsCommentInjection(String sql) {
        // 单行注释 --
        if (sql.contains("--")) {
            return true;
        }
        // 多行注释 /* */
        if (sql.contains("/*") && sql.contains("*/")) {
            return true;
        }
        return false;
    }

    /**
     * 移除SQL注释
     */
    private String removeComments(String sql) {
        // 移除单行注释
        String result = sql.replaceAll("--.*$", "");
        // 移除多行注释
        result = result.replaceAll("/\\*.*?\\*/", "");
        return result;
    }

    /**
     * 检测危险SQL
     */
    private ValidationResult checkDangerousSql(String sql) {
        for (Pattern pattern : DANGEROUS_PATTERNS) {
            if (pattern.matcher(sql).find()) {
                String match = pattern.pattern();
                return ValidationResult.fail("禁止执行危险SQL: " + extractKeyword(match));
            }
        }
        // 破坏性 DDL 默认拒绝：这类操作不可逆，且编辑器已有的执行审计只能事后追溯。
        // 开关默认关闭，需要维护时由运维临时开启，避免长期开放形成常态风险敞口。
        if (!allowDestructiveDdl) {
            for (Pattern pattern : DESTRUCTIVE_DDL_PATTERNS) {
                if (pattern.matcher(sql).find()) {
                    return ValidationResult.fail("禁止执行破坏性DDL（DROP 表/索引/视图、删除列等）；"
                        + "确需执行请由运维开启 database.sql.allow-destructive-ddl");
                }
            }
        }
        return ValidationResult.pass();
    }

    /**
     * 检测SQL注入
     */
    private ValidationResult checkSqlInjection(String sql) {
        String upperSql = sql.toUpperCase(Locale.ROOT);

        // 检测UNION注入
        if (upperSql.contains("UNION")) {
            // 检查UNION后的SELECT是否合法
            if (!Pattern.matches("(?i).*UNION\\s+(ALL\\s+)?SELECT\\s+.*", sql)) {
                return ValidationResult.fail("检测到异常的UNION语句");
            }
        }

        // 检测关键字注入
        for (String keyword : SQL_INJECTION_KEYWORDS) {
            Pattern pattern = Pattern.compile("(?i)\\b" + keyword + "\\b");
            if (pattern.matcher(sql).find()) {
                // EXEC/EXECUTE需要特殊处理（存储过程调用）
                if ("EXEC".equalsIgnoreCase(keyword) || "EXECUTE".equalsIgnoreCase(keyword)) {
                    if (!Pattern.matches("(?i).*\\bEXEC(UTE)?\\s+\\w+\\s*\\(.*\\).*", sql)) {
                        return ValidationResult.fail("禁止执行动态SQL");
                    }
                } else {
                    return ValidationResult.fail("检测到SQL注入风险关键字: " + keyword);
                }
            }
        }

        return ValidationResult.pass();
    }

    /**
     * 检测DELETE无WHERE
     */
    private boolean containsDeleteWithoutWhere(String sql) {
        String upperSql = sql.toUpperCase(Locale.ROOT).trim();
        if (!upperSql.startsWith("DELETE")) {
            return false;
        }
        // 移除DELETE FROM table部分，检查后面是否有WHERE
        String afterDelete = upperSql.replaceFirst("(?i)^DELETE\\s+FROM\\s+\\w+\\s*", "");
        // 如果直接是分号或END，说明没有WHERE
        return afterDelete.trim().isEmpty() ||
               afterDelete.trim().equals(";") ||
               !afterDelete.toUpperCase(Locale.ROOT).contains("WHERE");
    }

    /**
     * 检测UPDATE无WHERE
     */
    private boolean containsUpdateWithoutWhere(String sql) {
        String upperSql = sql.toUpperCase(Locale.ROOT).trim();
        if (!upperSql.startsWith("UPDATE")) {
            return false;
        }
        // 移除UPDATE table SET部分，检查后面是否有WHERE
        String afterSet = upperSql.replaceFirst("(?i)^UPDATE\\s+\\w+\\s+SET\\s+.*", "");
        // 检查SET后面的内容是否有WHERE
        String setPart = upperSql.replaceFirst("(?i)^UPDATE\\s+\\w+\\s+SET\\s+", "");
        int whereIndex = setPart.toUpperCase(Locale.ROOT).indexOf("WHERE");
        if (whereIndex == -1) {
            return true;
        }
        String afterWhere = setPart.substring(whereIndex + 5).trim();
        // WHERE后面必须有内容且不为空
        return afterWhere.isEmpty() || afterWhere.equals(";") || afterWhere.matches("^\\d+\\s*;?$");
    }

    /**
     * 判断是否为DDL
     */
    private boolean isDdl(String upperSql) {
        return upperSql.startsWith("CREATE") ||
               upperSql.startsWith("ALTER") ||
               upperSql.startsWith("DROP") ||
               upperSql.startsWith("TRUNCATE") ||
               upperSql.startsWith("RENAME");
    }

    /**
     * 提取关键字
     */
    private String extractKeyword(String pattern) {
        Matcher matcher = Pattern.compile("\\b(DROP|TRUNCATE|GRANT|REVOKE|CREATE|ALTER|SHUTDOWN|KILL)\\b",
                Pattern.CASE_INSENSITIVE).matcher(pattern);
        if (matcher.find()) {
            return matcher.group(1).toUpperCase(Locale.ROOT);
        }
        return "未知危险操作";
    }
}
