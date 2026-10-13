package org.flowengine.workflow.infrastructure.support.sql;

import java.util.Optional;
import java.util.Set;

/**
 * 只读 SQL 准入校验器（自包含，无 Spring 依赖）。
 * <p>
 * 20261013-背景：台账数据源的 SQL 文本来自配置表 {@code fe_wf_ledger_config.data_source}，
 * 能写这条配置的人即可注入任意 SQL。本类只做「准入判定」，不做解析、不连库、不改写 SQL。
 *
 * <p>
 * 20261013-设计取舍：这里刻意<b>不做</b>「剥离注释后继续校验」，而是<b>直接拒绝任何注释</b>。
 * 原因：一旦允许注释存在，「校验时看到的文本」与「数据库真正执行的文本」就分属两套词法规则，
 * 而 MySQL 的 {@code /*! ... *}{@code /} 版本注释、PostgreSQL 的嵌套注释等差异会让任何剥离实现都存在
 * 可被构造的绕过。对管理员手写的 SELECT 而言注释没有刚需，拒绝即可根除这类差异。
 */
public final class ReadOnlySqlGuard {

    /** 20261013-只放行以 SELECT / WITH 开头的语句，其余（INSERT/UPDATE/…）由首关键字规则拦掉 */
    private static final Set<String> ALLOWED_LEADING_KEYWORDS = Set.of("SELECT", "WITH");

    /**
     * 20261013-危险关键字：按标识符词边界精确匹配（而非子串包含），
     * 否则 OFFSET 里的 "SET"、COLUMN_SET 之类标识符会被误杀。
     * 其中 INTO 必须单独列出：{@code SELECT ... INTO t} 会建表并写入，属于写操作。
     */
    private static final Set<String> FORBIDDEN_KEYWORDS = Set.of(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", "TRUNCATE",
            "GRANT", "REVOKE", "COPY", "CALL", "DO", "VACUUM", "EXECUTE",
            "SET", "INTO", "LOCK", "COMMIT", "ROLLBACK");

    private ReadOnlySqlGuard() {
    }

    /**
     * 校验 SQL 是否为可放行的只读查询。
     *
     * @throws IllegalArgumentException 拒绝时抛出，异常信息即拒绝原因
     */
    public static void validate(String sql) {
        Optional<String> reason = check(sql);
        if (reason.isPresent()) {
            throw new IllegalArgumentException(reason.get());
        }
    }

    /**
     * 校验并返回拒绝原因，便于调用方记日志。
     *
     * @return 空表示通过；非空即拒绝原因
     */
    public static Optional<String> check(String sql) {
        if (sql == null || sql.isBlank()) {
            return Optional.of("SQL 不能为空");
        }
        ScanResult scan = scan(sql);
        if (scan.unterminated) {
            return Optional.of("SQL 存在未闭合的引号或注释");
        }
        if (scan.hasComment) {
            return Optional.of("SQL 不允许包含注释");
        }

        String sanitized = scan.sanitized;
        // 20261013-按最严口径：清洗后出现任何分号即拒绝，尾部多余分号（空语句）同样拒绝
        if (sanitized.indexOf(';') >= 0) {
            return Optional.of("只允许单条语句，SQL 中不允许出现分号");
        }

        String leading = firstIdentifier(sanitized);
        if (leading == null || !ALLOWED_LEADING_KEYWORDS.contains(leading)) {
            return Optional.of("只允许 SELECT / WITH 只读查询");
        }

        for (String identifier : identifiers(sanitized)) {
            if (FORBIDDEN_KEYWORDS.contains(identifier)) {
                return Optional.of("SQL 包含被禁止的关键字: " + identifier);
            }
        }
        return Optional.empty();
    }

    /**
     * 判断该 SQL 是否缺少<b>顶层</b> LIMIT，因而需要调用方包裹一层行数上限再执行。
     * <p>
     * 20261013-为什么需要：台账数据源的 SQL 是配置来的，一旦配置者（或攻破配置的人）省掉 LIMIT，
     * 一次查询就能把整表拉进内存，属于最容易被忽略的 DoS 面。
     * <p>
     * 20261013-为什么只认顶层：{@code SELECT * FROM (SELECT ... LIMIT 1) x} 的 LIMIT 约束的是内层子查询，
     * 外层结果集仍然是全量，不能算作已限流。
     *
     * @return true 表示没有顶层 LIMIT，调用方应包裹行数上限后再校验
     */
    public static boolean requiresRowLimitWrap(String sql) {
        if (sql == null || sql.isBlank()) {
            // 20261013-空 SQL 本身会被 check 拒掉；此处返回 true 让调用方走同一条包裹路径
            return true;
        }
        ScanResult scan = scan(sql);
        if (scan.unterminated) {
            return true;
        }
        return !containsTopLevelLimit(scan.sanitized);
    }

    /**
     * 单趟扫描：剥离注释、把字符串字面量整体替换为 {@code ''}，得到用于后续判定的文本。
     * <p>
     * 20261013-为什么要做字面量屏蔽：{@code SELECT * FROM t WHERE memo = '-- not a comment'} 里的 {@code --}
     * 不是注释，{@code SELECT 'DROP TABLE x'} 里的 DROP 也不是关键字。不屏蔽就会误判。
     * 20261013-未闭合的引号/注释一律按拒绝处理（fail-closed），不能依赖剩余文本恰好还能解析。
     */
    private static ScanResult scan(String sql) {
        StringBuilder sanitized = new StringBuilder(sql.length());
        boolean hasComment = false;
        boolean unterminated = false;
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                hasComment = true;
                i = skipToLineEnd(sql, i + 2);
                sanitized.append(' ');
            } else if (c == '#') {
                hasComment = true;
                i = skipToLineEnd(sql, i + 1);
                sanitized.append(' ');
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                hasComment = true;
                int end = sql.indexOf("*/", i + 2);
                if (end < 0) {
                    unterminated = true;
                    break;
                }
                i = end + 2;
                sanitized.append(' ');
            } else if (c == '\'' || c == '"' || c == '`') {
                int next = skipQuoted(sql, i, c);
                if (next < 0) {
                    unterminated = true;
                    break;
                }
                i = next;
                sanitized.append("''");
            } else {
                sanitized.append(c);
                i++;
            }
        }
        return new ScanResult(sanitized.toString(), hasComment, unterminated);
    }

    private static int skipToLineEnd(String sql, int from) {
        int i = from;
        while (i < sql.length() && sql.charAt(i) != '\n' && sql.charAt(i) != '\r') {
            i++;
        }
        return i;
    }

    /**
     * 20261013-同时兼容 '' 转义与反斜杠转义：MySQL 默认允许 \' ，若只认前者会把合法字面量截断，
     * 截断后的剩余文本反而可能被当成 SQL 关键字扫描。
     *
     * @return 引号闭合后的下标；未闭合返回 -1
     */
    private static int skipQuoted(String sql, int start, char quote) {
        int i = start + 1;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (c == '\\' && i + 1 < sql.length()) {
                i += 2;
                continue;
            }
            if (c == quote) {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            i++;
        }
        return -1;
    }

    /**
     * 提取标识符序列，等价于按词边界切分（{@code DROP_TABLE} 不会被误判成 DROP）。
     */
    private static java.util.List<String> identifiers(String sanitized) {
        java.util.List<String> result = new java.util.ArrayList<>();
        int i = 0;
        int n = sanitized.length();
        while (i < n) {
            if (isIdentifierStart(sanitized.charAt(i))) {
                int start = i;
                while (i < n && isIdentifierPart(sanitized.charAt(i))) {
                    i++;
                }
                result.add(sanitized.substring(start, i).toUpperCase(java.util.Locale.ROOT));
            } else {
                i++;
            }
        }
        return result;
    }

    private static String firstIdentifier(String sanitized) {
        for (String identifier : identifiers(sanitized)) {
            return identifier;
        }
        return null;
    }

    private static boolean containsTopLevelLimit(String sanitized) {
        int depth = 0;
        int i = 0;
        int n = sanitized.length();
        while (i < n) {
            char c = sanitized.charAt(i);
            if (c == '(') {
                depth++;
                i++;
            } else if (c == ')') {
                depth--;
                i++;
            } else if (isIdentifierStart(c)) {
                int start = i;
                while (i < n && isIdentifierPart(sanitized.charAt(i))) {
                    i++;
                }
                if (depth == 0 && "LIMIT".equals(sanitized.substring(start, i).toUpperCase(java.util.Locale.ROOT))) {
                    return true;
                }
            } else {
                i++;
            }
        }
        return false;
    }

    private static boolean isIdentifierStart(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }

    private static boolean isIdentifierPart(char c) {
        return isIdentifierStart(c) || (c >= '0' && c <= '9') || c == '$';
    }

    private record ScanResult(String sanitized, boolean hasComment, boolean unterminated) {
    }
}