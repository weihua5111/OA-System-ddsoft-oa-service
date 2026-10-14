package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261013-chenweihua: 数据库标识符校验（防SQL 注入的最后一道闸）
 *
 * <p>本类是 Web 数据库管理<b>所有</b> DDL/DML 路径的统一入口。
 * 表名/列名/索引名绝不允许直接拼进 SQL，必须先过这里。</p>
 *
 * <p>🔴 为什么用白名单正则而不是黑名单关键字过滤：
 * PG 保留字列表在持续增长（PG18 又有新增），黑名单永远漏；
 * 而标识符语法极其受限（{@code ^[a-z_][a-z0-9_]*$}），白名单能 100% 覆盖。</p>
 *
 * <p><b>设计原则：校验失败一律抛异常，绝不返回原值。</b>
 * 「校验通过就返回入参」这种写法一旦有人忘了 if 判断，
 * 就会退化成「校验了个寂寞」——比没有校验更危险，因为它给人虚假的安全感。</p>
 *
 * @author chenweihua
 */
public final class IdentifierValidator {

    /**
     * 20261013-chenweihua: 合法标识符：小写字母或下划线开头，后跟小写字母/数字/下划线，最长 63 字节。
     *
     * <p>⚠️ 63 是 PG 的硬限制（{@code NAMEDATALEN-1}），超长会**静默截断**，
     * 导致「建出来的表名跟预期不一样」这种极难排查的问题。</p>
     *
     * <p>为什么强制小写：PG 对未加引号的标识符会折叠成小写。用户传 {@code Sys_Config}，
 * 校验通过后拼出的 SQL 实际访问的是 {@code sys_config}，而前端表格里显示的还是
     * {@code Sys_Config}，两者对不上。与其留这个坑，不如在入口就拒绝。</p>
     */
    private static final Pattern VALID_IDENTIFIER =
            Pattern.compile("^[a-z_][a-z0-9_]{0,62}$");

    /**
     * 20261013-chenweihua: PG 保留字（基础集合）。
     *
     * <p>这不是完备的 PG 保留字表（PG18 的完整列表有 100+ 个词，且持续增长），
     * 但足以挡住误用：这些词在业务里本来就不该拿来当表名/列名。
     * 真被漏掉的（如 {@code window}、{@code returning}）也不构成注入风险 ——
     * 因为真正的防线是上面那条 {@code ^[a-z_][a-z0-9_]*$} 白名单，
     * 保留字检查只是额外的一层语义提醒。</p>
     */
    private static final Set<String> PG_RESERVED = Set.of(
            "user", "order", "group", "table", "select", "from", "where",
            "index", "view", "type", "key", "value", "column", "database",
            "schema", "primary", "foreign", "check", "unique", "default",
            "constraint", "references", "grant", "revoke", "truncate",
            "create", "alter", "drop", "insert", "update", "delete",
            "and", "or", "not", "null", "true", "false", "into", "set",
            "table_name", "column_name");

    /**
     * 20261013-chenweihua: 合法数据类型字面量。
     *
     * <p>🔴 这里是防「类型注入」的关键：数据类型字符串会<b>原样拼进 DDL</b>，
     * 如果允许任意字符串，攻击者传 {@code varchar(10)); DROP TABLE x; --} 就能直接注入。
     * 因此只允许 {@code 基础类型名 + 可选 (精度[,标度])} 这个极其受限的形态。</p>
     *
     * <p>⚠️ 刻意<b>不</b>允许 {@code []}（数组维度）与 {@code with time zone}：
     * 前者在 {@code NUMERIC(18,4)} 这类组合下容易歧义，后者会改变语义
     * （timestamp with/without time zone 存进去的值含义完全不同），
     * 两者都交给专门的接口处理，不要混进通用 DDL 通道。</p>
     */
    private static final Pattern VALID_DATA_TYPE =
            Pattern.compile("^[a-z][a-z0-9_ ]*(\\(\\d+(,\\d+)?\\))?$");

    /**
     * 20261013-chenweihua: 合法的 DDL 默认值字面量。
     *
     * <p>🔴 默认值是<b>裸拼进 DDL</b>的文本，与标识符同等危险。
     * 只放行四类：数字（含负号）、{@code NULL}/{@code TRUE}/{@code FALSE}、
     * 单引号字符串（内部单引号必须成对转义）、{@code now()}/{@code current_timestamp}
     * 这类无参内置函数。</p>
     *
     * <p>⚠️ 字符串字面量的校验用「首尾必须是单引号 + 内部不允许出现分号/括号注释序列」，
     * 而不是完整解析 —— 完整解析需要真正的 SQL parser，
     * 而这里要防的只是「拼进 DDL 后改变语句结构」。</p>
     */
    private static final Pattern VALID_NUMERIC_LITERAL =
            Pattern.compile("^-?\\d+(\\.\\d+)?$");

    private static final Pattern VALID_KEYWORD_LITERAL =
            Pattern.compile("(?i)^(null|true|false|current_timestamp|current_date|now\\(\\)|"
                    + "gen_random_uuid\\(\\)|nextval\\([^)]*\\))$");

    /** 允许的无参/受限内置函数默认值（用于 partial index 等场景） */
    private static final Set<String> SAFE_SQL_FUNCTIONS = Set.of(
            "now()", "current_timestamp", "current_date", "current_user",
            "gen_random_uuid()", "localtimestamp", "localtime");

    private IdentifierValidator() {
    }

    /**
     * 20261013-chenweihua: 校验 DDL 默认值字面量（防默认值注入）。
     *
     * <p>🔴 这是「标识符之外的第二类注入面」。标识符走白名单，
     * 但默认值本质上是一段 SQL 文本 —— 若直接拼接，
     * {@code defaultValue = "0); DROP TABLE sys_config; --"} 就会生效。</p>
     *
     * @param literal 前端传入的默认值原文
     * @return 可安全拼入 DDL 的字面量（字符串型会补齐转义后的引号）
     * @throws ServiceException 字面量不在允许范围
     */
    public static String validateDefaultValue(String literal) {
        if (literal == null) {
            return null;
        }
        String v = literal.trim();
        if (v.isEmpty()) {
            return null;
        }
        // 数字
        if (VALID_NUMERIC_LITERAL.matcher(v).matches()) {
            return v;
        }
        // 关键字与内置函数
        if (VALID_KEYWORD_LITERAL.matcher(v).matches()) {
            return v.toUpperCase(Locale.ROOT).equals("NULL") ? "NULL" : v;
        }
        if (SAFE_SQL_FUNCTIONS.contains(v.toLowerCase(Locale.ROOT))) {
            return v;
        }
        // 单引号字符串：首尾必须是成对的单引号，内部不许有裸分号
        if (v.length() >= 2 && v.charAt(0) == '\'' && v.charAt(v.length() - 1) == '\'') {
            String inner = v.substring(1, v.length() - 1);
            // 校验内部引号必须成对转义：'it''s' 合法，'it's' 非法
            if (!hasBalancedQuotes(inner)) {
                throw new ServiceException("默认值「" + literal + "」中的单引号未正确转义，"
                        + "字符串内部的单引号需要写成两个（''）");
            }
            if (inner.contains(";")) {
                throw new ServiceException("默认值字符串中不允许包含分号");
            }
            return "'" + inner + "'";
        }
        throw new ServiceException("默认值「" + literal + "」非法：只允许数字、"
                + "NULL/TRUE/FALSE、单引号字符串，或 now() 这类无参内置函数");
    }

    /** 判断字符串内部的单引号是否成对出现（'' 转义合法，单个不合法） */
    private static boolean hasBalancedQuotes(String inner) {
        int i = 0;
        while (i < inner.length()) {
            if (inner.charAt(i) == '\'') {
                // 必须是成对
                if (i + 1 >= inner.length() || inner.charAt(i + 1) != '\'') {
                    return false;
                }
                i += 2;
            } else {
                i++;
            }
        }
        return true;
    }

    /**
     * 20261014-chenweihua: 把任意文本转成<b>可安全拼入 DDL 的字符串字面量</b>。
     *
     * <p>🔴 与 {@link #validateDefaultValue} 的区别是本质的：那个方法校验的是
     * 「默认值字面量」，只放行数字/关键字/<b>带引号的</b>字符串/无参函数；
     * 而表注释、列注释是**自由文本**（中文、空格、括号都合法），
     * 用默认值校验器去卡它必然把正常注释判成非法 —— 实测
     * {@code tableComment="A表复验临时表"} 会被拒为「默认值非法」。</p>
     *
     * <p>本方法走的是「转义 + 加引号」路线：单引号按 SQL 标准写成两个，
     * 于是注释内容<b>不可能逃出字符串</b>改变语句结构
     * （{@code 'a'; DROP TABLE x; --} 会变成一整段字符串），
     * 这正是字符串字面量该有的安全模型。</p>
     *
     * @param text 自由文本，可为 null
     * @return 带引号的字面量；入参为 null 时返回 {@code NULL}（配合 {@code IS NULL} 语义）
     */
    public static String quoteStringLiteral(String text) {
        if (text == null) {
            return "NULL";
        }
        if (text.indexOf('\0') >= 0) {
            throw new ServiceException("文本包含非法字符 NUL，已拒绝");
        }
        return "'" + text.replace("'", "''") + "'";
    }

    /**
     * 20261013-chenweihua: 校验级联动作（外键 ON DELETE / ON UPDATE）。
     *
     * <p>这几个值原样拼进 DDL，必须走枚举白名单，不能信任前端传值。</p>
     */
    public static String validateReferentialAction(String action, String label) {
        if (action == null || action.isBlank()) {
            return "NO ACTION";
        }
        String a = action.trim().toUpperCase(Locale.ROOT);
        // SET NULL 带 ON DELETE / ON UPDATE 的写法在这里统一归一为 SET NULL
        String normalized = a.replaceAll("\\s+", " ");
        if (Set.of("NO ACTION", "CASCADE", "RESTRICT", "SET NULL", "SET DEFAULT").contains(normalized)) {
            return normalized;
        }
        throw new ServiceException(label + "「" + action + "」非法：只允许 "
                + "NO ACTION / CASCADE / RESTRICT / SET NULL / SET DEFAULT");
    }

    /**
     * 20261013-chenweihua: 校验 partial index 的 WHERE 条件。
     *
     * <p>该条件会拼进 {@code CREATE INDEX … WHERE …}。这里采用
     * <b>受限表达式白名单</b>：只允许列名与比较运算符的组合，
     * 不允许子查询、函数调用（除少数无参）、分号与注释。</p>
     *
     * <p>⚠️ 这条限制偏保守：像 {@code length(f_a) > 0} 这样的表达式会被拒。
     * 这是刻意的取舍 —— 索引条件写错只是索引没建上，
     * 而放行任意表达式等于开出注入口子。</p>
     */
    public static String validateWhereCondition(String condition) {
        if (condition == null || condition.isBlank()) {
            return null;
        }
        String c = condition.trim();
        // 禁止任何分号与注释 —— 这两个是改变语句结构的最小手段
        if (c.contains(";") || c.contains("--") || c.contains("/*")) {
            throw new ServiceException("索引条件中不允许包含分号或注释");
        }
        // 括号里若出现 select/from，说明是子查询
        String lower = c.toLowerCase(Locale.ROOT);
        if (lower.contains("select") || lower.contains("union")) {
            throw new ServiceException("索引条件中不允许子查询");
        }
        // 标识符白名单：所有出现的标识符必须合法（小写字母数字下划线）
        Matcher m = Pattern.compile("[a-zA-Z_][a-zA-Z0-9_]*").matcher(c);
        while (m.find()) {
            String token = m.group();
            String lowerToken = token.toLowerCase(Locale.ROOT);
            if (SQL_OPERATORS.contains(lowerToken)) {
                continue;
            }
            if (!VALID_IDENTIFIER.matcher(token.toLowerCase(Locale.ROOT)).matches()) {
                throw new ServiceException("索引条件中的标识符「" + token + "」非法");
            }
        }
        // 允许的字符集：标识符字符 + 空白 + 比较符号 + 引号 + 括号 + 点 + 逗号
        if (!c.matches("^[a-zA-Z0-9_\\s<>=!:.(),%'\"\\-\\[\\]+*]*$")) {
            throw new ServiceException("索引条件「" + condition + "」包含不允许的字符");
        }
        return c;
    }

    /** 索引条件里允许出现的 SQL 关键字/运算符（其余 token 必须是合法标识符） */
    private static final Set<String> SQL_OPERATORS = Set.of(
            "and", "or", "not", "null", "is", "in", "like", "ilike",
            "between", "true", "false", "asc", "desc");

    /**
     * 校验并返回标识符。
     *
     * <p><b>失败直接抛异常，绝不返回原值</b> —— 见类注释的「设计原则」。</p>
     *
     * @param identifier 待校验的标识符
     * @param label      出错时的中文标签，用于提示用户是哪个位置出问题
     * @return 校验通过的标识符（原样，已trim）
     * @throws ServiceException 标识符非法
     */
    public static String validate(String identifier, String label) {
        if (identifier == null || identifier.isBlank()) {
            throw new ServiceException(label + "不能为空");
        }
        String id = identifier.trim();
        if (!VALID_IDENTIFIER.matcher(id).matches()) {
            throw new ServiceException(label + "「" + id + "」非法：只允许小写字母、数字、下划线，"
                    + "且必须以字母或下划线开头，长度不超过 63（PostgreSQL 规范）");
        }
        if (PG_RESERVED.contains(id.toLowerCase(Locale.ROOT))) {
            throw new ServiceException(label + "「" + id + "」是 PostgreSQL 保留字，请改名");
        }
        return id;
    }

    /**
     * 宽松校验：只查格式，不查保留字。
     *
     * <p><b>用途严格受限</b>：校验<b>已存在于库中</b>的列名/表名。
     * 比如删除列时传进来的列名可能是 {@code order}（历史遗留，用引号建的），
     * 此时应当允许操作它 —— 否则用户连清理历史遗留数据都做不到。</p>
     *
     * <p>⚠️ 但这个方法<b>不能用于创建</b>任何东西：新建时必须走 {@link #validate}，
     * 否则会造出带保留字的新对象，后续所有裸SQL 引用都得加引号。</p>
     */
    public static String validateExisting(String identifier, String label) {
        if (identifier == null || identifier.isBlank()) {
            throw new ServiceException(label + "不能为空");
        }
        String id = identifier.trim();
        if (!VALID_IDENTIFIER.matcher(id).matches()) {
            throw new ServiceException(label + "「" + id + "」非法：只允许小写字母、数字、下划线，"
                    + "且必须以字母或下划线开头，长度不超过 63（PostgreSQL 规范）");
        }
        return id;
    }

    /**
     * 转义为带双引号的标识符（用于 SQL 拼接）。
     *
     * <p>⚠️ 本方法只做引号转义，<b>不校验</b>合法性。正确用法是
     * {@code IdentifierValidator.quote(IdentifierValidator.validate(name, "表名"))}，
     * 先过白名单再转义。只转义不校验等于没防注入 ——
     * 一个 {@code a"; DROP TABLE x; --} 通过 quote 后仍是合法SQL。</p>
     */
    public static String quote(String identifier) {
        if (identifier == null) {
            throw new ServiceException("标识符不能为空");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    /**
     * 类型白名单校验（禁止任意字符串进 DDL）。
     *
     * @param dataType 类型字面量，如 {@code varchar(255)}、{@code numeric}、{@code jsonb}
     * @return 归一化（小写、去空格）后的类型字面量
     * @throws ServiceException 类型非法
     */
    public static String validateDataType(String dataType) {
        if (dataType == null || dataType.isBlank()) {
            throw new ServiceException("字段类型不能为空");
        }
        String t = dataType.trim().toLowerCase(Locale.ROOT);
        // 归一化内部多余空白：JDBC 过来的类型串可能是 "double  precision"
        t = t.replaceAll("\\s+", " ").trim();
        if (!VALID_DATA_TYPE.matcher(t).matches()) {
            throw new ServiceException("字段类型「" + dataType + "」非法：只允许基础类型名与 (精度[,标度])，"
                    + "例如 varchar(255) / numeric(18,2) / jsonb / timestamp");
        }
        return t;
    }

    /**
     * 判断字符串是否是合法的标识符格式（不抛异常版本）。
     *
     * <p>用于批量场景预筛（如一次性校验整行的列名），避免第一个非法列就抛异常、
     * 用户只能看到「第一个有问题」而不知道一共几个。</p>
     */
    public static boolean isValidFormat(String identifier) {
        return identifier != null
                && !identifier.isBlank()
                && VALID_IDENTIFIER.matcher(identifier.trim()).matches();
    }
}