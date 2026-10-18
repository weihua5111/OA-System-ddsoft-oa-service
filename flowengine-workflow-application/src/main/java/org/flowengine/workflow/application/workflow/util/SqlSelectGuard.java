package org.flowengine.workflow.application.workflow.util;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 工作流「自定义 SQL 数据源」的只读语句守卫。
 *
 * <p><b>它解决什么问题</b>：{@code StepFormDataSource} 允许流程设计者保存一段 SQL，
 * 运行时由 {@code JdbcTemplate} 直接执行并把结果回显给调用方。这条链路上原本只有
 * 「把 {@code ${key}} 占位符改写成 {@code ?}」的参数化处理，SQL 的<b>语句类型</b>与
 * <b>结构</b>完全没有约束——一段 {@code DELETE} 或 {@code SELECT ... INTO OUTFILE}
 * 会被原样执行。占位符参数化防的是「值污染结构」，防不住「结构本身就是恶意的」。
 *
 * <p><b>设计取舍</b>：
 * <ul>
 *   <li>只做「单条只读 SELECT」判定，不做完整 SQL 解析（不引入 JSqlParser，
 *       避免为一个低频入口增加依赖与版本风险）。判定采用「去注释 → 去字符串 →
 *       首关键字白名单 + 危险词黑名单 + 分号检查」，对绕过的写法一律拒绝（fail-closed）。</li>
 *   <li>不改变 SQL 语义，只在缺少 {@code LIMIT} 时补一条上限，防止一次查询拉全表。</li>
 *   <li>黑名单里的词都按<b>整词</b>匹配，因此 {@code update_time}、{@code delete_flag}
 *       这类列名不会被误杀。</li>
 * </ul>
 *
 * <p><b>它不能替代什么</b>：真正的根治是「不接受前端提交 SQL 文本，只接受数据集 ID」。
 * 本类是存量数据与设计期自由 SQL 的兜底，不能替代数据库侧的只读账号授权。
 *
 * @author chenweihua
 * @since JDK 25
 */
public final class SqlSelectGuard {

    /** 语句必须以 SELECT 或 WITH 开头（允许前置括号，如 {@code (SELECT ...)}）。 */
    private static final Pattern SELECT_PREFIX =
            Pattern.compile("^\\(*\\s*(select|with)\\b", Pattern.CASE_INSENSITIVE);

    /** 是否已带行数限制。 */
    private static final Pattern HAS_LIMIT =
            Pattern.compile("\\blimit\\s+\\d+", Pattern.CASE_INSENSITIVE);

    /**
     * 危险关键字：这些词一旦出现在 SELECT 结构里，只可能是数据修改、DDL、权限变更、
     * 文件读写或人为拖慢查询。
     *
     * <p>刻意<b>不</b>收录 {@code comment} / {@code copy} / {@code analyze} / {@code replace}
     * 等既可能是列名或内置函数、又只能作为顶层语句出现的词——顶层语句已由「必须 SELECT
     * 开头」拦住；误杀正常业务 SQL 的代价比漏判这些词更高。
     */
    private static final Pattern FORBIDDEN_KEYWORDS = Pattern.compile(
            "\\b("
                    // 数据修改（含 PG 12+ 的可写 CTE：WITH x AS (INSERT ...)）
                    + "insert|update|delete|merge"
                    // DDL / 权限
                    + "|drop|alter|create|truncate|grant|revoke"
                    // SELECT ... INTO / 导出文件
                    + "|into|outfile|dumpfile"
                    // 锁
                    + "|for\\s+update|for\\s+share|lock\\s+in\\s+share\\s+mode"
                    // 文件读取 / 命令执行 / 外连
                    + "|pg_read_file|pg_read_binary_file|pg_ls_dir|pg_stat_file|lo_import|lo_export"
                    + "|dblink|xp_cmdshell|load_file|sp_executesql"
                    + ")\\b",
            Pattern.CASE_INSENSITIVE);

    /**
     * 函数形式的危险调用。单独一条规则是因为「函数名 + 左括号」后面通常紧跟参数，
     * 若与上面的规则共用尾部 {@code \b}，{@code sleep ( 1 )} 这类带空格的写法会漏判。
     */
    private static final Pattern FORBIDDEN_FUNCTIONS = Pattern.compile(
            "(pg_sleep|benchmark|sleep)\\s*\\(",
            Pattern.CASE_INSENSITIVE);


    private SqlSelectGuard() {
    }

    /**
     * 校验并把 SQL 规整为「单条只读 SELECT」。
     *
     * @param rawSql 设计者保存的 SQL 原文
     * @param maxRows 无 LIMIT 时追加的行数上限，必须为正数
     * @return 可执行 SQL（已去注释、去尾分号、必要时补 LIMIT）
     * @throws IllegalArgumentException 非单条 SELECT 或命中危险关键字
     */
    public static String toReadOnlySelect(String rawSql, int maxRows) {
        if (maxRows <= 0) {
            throw new IllegalArgumentException("maxRows 必须为正数");
        }
        ScanResult scan = scan(rawSql);

        String masked = scan.masked().trim();
        if (masked.isEmpty()) {
            throw new IllegalArgumentException("SQL 不能为空");
        }
        if (!SELECT_PREFIX.matcher(masked).find()) {
            throw new IllegalArgumentException("仅允许 SELECT 查询语句");
        }
        var forbidden = FORBIDDEN_KEYWORDS.matcher(masked);
        if (forbidden.find()) {
            throw new IllegalArgumentException("SQL 含不允许的关键字: "
                    + forbidden.group(1).toUpperCase(Locale.ROOT));
        }
        var forbiddenFunction = FORBIDDEN_FUNCTIONS.matcher(masked);
        if (forbiddenFunction.find()) {
            throw new IllegalArgumentException("SQL 含不允许的函数调用: "
                    + forbiddenFunction.group(1).toUpperCase(Locale.ROOT));
        }

        String cleaned = stripTrailingSemicolon(scan.cleaned().trim());
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("SQL 不能为空");
        }
        if (HAS_LIMIT.matcher(masked).find()) {
            return cleaned;
        }
        return cleaned + "\nLIMIT " + maxRows;
    }

    /**
     * 仅校验不规整，供「保存时」使用（入库保留设计者原文，执行时再规整）。
     *
     * @param rawSql SQL 原文
     * @throws IllegalArgumentException 校验不通过
     */
    public static void assertReadOnlySelect(String rawSql) {
        toReadOnlySelect(rawSql, 1);
    }

    /**
     * 一次扫描同时产出两份文本：
     * <ul>
     *   <li>{@code cleaned}：去掉注释、保留字符串字面量，用于最终执行；</li>
     *   <li>{@code masked}：在 {@code cleaned} 基础上把字符串内容替换为空格，
     *       用于关键字与首词判定，避免 {@code WHERE remark = 'delete'} 被误杀。</li>
     * </ul>
     * 扫描过程中若在字符串外遇到「非末尾分号」，直接判定为多语句并拒绝。
     */
    private static ScanResult scan(String rawSql) {
        if (rawSql == null) {
            throw new IllegalArgumentException("SQL 不能为空");
        }
        StringBuilder cleaned = new StringBuilder(rawSql.length());
        StringBuilder masked = new StringBuilder(rawSql.length());

        boolean inSingle = false;
        boolean inDouble = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;

        for (int i = 0; i < rawSql.length(); i++) {
            char c = rawSql.charAt(i);
            char next = i + 1 < rawSql.length() ? rawSql.charAt(i + 1) : '\0';

            if (inLineComment) {
                if (c == '\n') {
                    inLineComment = false;
                    cleaned.append(' ');
                    masked.append(' ');
                }
                continue;
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                    cleaned.append(' ');
                    masked.append(' ');
                }
                continue;
            }
            if (inSingle) {
                cleaned.append(c);
                masked.append(c == '\'' ? '\'' : ' ');
                if (c == '\'') {
                    if (next == '\'') {
                        cleaned.append(next);
                        masked.append('\'');
                        i++;
                    } else {
                        inSingle = false;
                    }
                }
                continue;
            }
            if (inDouble) {
                cleaned.append(c);
                masked.append(c == '"' ? '"' : ' ');
                if (c == '"') {
                    if (next == '"') {
                        cleaned.append(next);
                        masked.append('"');
                        i++;
                    } else {
                        inDouble = false;
                    }
                }
                continue;
            }

            if (c == '-' && next == '-') {
                inLineComment = true;
                i++;
                continue;
            }
            if (c == '/' && next == '*') {
                inBlockComment = true;
                i++;
                continue;
            }
            if (c == '\'') {
                inSingle = true;
            } else if (c == '"') {
                inDouble = true;
            }
            cleaned.append(c);
            masked.append(c);
        }
        assertSingleStatement(masked);
        return new ScanResult(cleaned.toString(), masked.toString());
    }

    /**
     * 多语句判定：{@code masked} 已去掉注释、并把字符串内容替换为空格，
     * 因此其中出现的分号一定是「字符串外的分号」。只允许「最后一个分号之后全为空白」。
     */
    private static void assertSingleStatement(StringBuilder masked) {
        int lastSemicolon = masked.lastIndexOf(";");
        if (lastSemicolon < 0) {
            return;
        }
        for (int i = lastSemicolon + 1; i < masked.length(); i++) {
            if (!Character.isWhitespace(masked.charAt(i))) {
                throw new IllegalArgumentException("不允许多条语句");
            }
        }
    }

    private static String stripTrailingSemicolon(String sql) {
        String result = sql;
        while (result.endsWith(";")) {
            result = result.substring(0, result.length() - 1).stripTrailing();
        }
        return result;
    }

    private record ScanResult(String cleaned, String masked) {
    }

    /**
     * 供批量校验场景使用的便捷方法（例如 sourceType=4 的 JSON 配置里嵌套了多条 SQL）。
     *
     * @param sqlList SQL 列表，允许为空
     * @throws IllegalArgumentException 任一语句校验失败
     */
    public static void assertAllReadOnly(List<String> sqlList) {
        if (sqlList == null || sqlList.isEmpty()) {
            return;
        }
        for (String sql : sqlList) {
            assertReadOnlySelect(sql);
        }
    }
}
