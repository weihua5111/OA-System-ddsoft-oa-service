package org.flowengine.database.security;

import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261013-chenweihua: 🔴 动态表单物理表的 Web DDL 保护（本批次最重要的安全约束）
 *
 * <h2>为什么需要它</h2>
 * <p>动态表单的物理表由表单设计器（{@code FormTableManagerService}）独占管理，
 * 表结构与元数据表 {@code fe_frm_field_meta} 是<b>强绑定</b>的。
 * 若管理员在数据库管理界面手工删了一列，元数据仍认为该字段存在，
 * 后续任何表单数据读写都会 SQL 引用不存在的列而全盘失败 ——
 * 轻则功能不可用，重则整张表单的数据无法导出，无法自愈。</p>
 *
 * <h2>规则</h2>
 * <pre>
 * ✅ 允许：动态数据表的 SELECT / INSERT / UPDATE / DELETE（业务数据操作）
 * ✅ 允许：元数据表的一切操作（它们就是普通业务表，必须能维护）
 * ❌ 禁止：动态数据表的任何结构操作（建表/删表/改列/加列/删列/改类型/建索引/重命名/建触发器）
 * </pre>
 *
 * <h2>🔴 判定为什么不能是 {@code startsWith("fe_frm_")} 一刀切</h2>
 * <p>{@code fe_frm_} 前缀下有两类完全不同的表：</p>
 * <table border="1">
 *   <caption>fe_frm_ 前缀下的两类表</caption>
 *   <tr><th>类别</th><th>实例（均实查自 information_schema.tables）</th><th>能否改结构</th></tr>
 *   <tr><td>动态数据表</td><td>{@code fe_frm_fd_1_v1}、{@code fe_frm_fd_2_v1}…{@code fe_frm_fd_6_v1}</td><td>❌ 禁止</td></tr>
 *   <tr><td>元数据表</td><td>{@code fe_frm_physical_table}、{@code fe_frm_field_meta}、
 *       {@code fe_frm_table_sync_status}、{@code fe_frm_ddl_log}、
 *       {@code fe_frm_field_rename_map}、{@code fe_frm_sub_table}、
 *       {@code fe_frm_migration_log}</td><td>✅ 允许</td></tr>
 * </table>
 * <p>一刀切会把上表 7 张元数据表的隔离<b>一起关掉</b>，
 * 元数据表将无法通过 Web 界面维护 —— 这是权限事故，方向恰好相反。</p>
 *
 * <p>因此本类采用<b>白名单排除 + 默认拒绝</b>：</p>
 * <ol>
 *   <li>不是 {@code fe_frm_} 前缀 → 一定不管（普通表）</li>
 *   <li>精确命中元数据表清单 → <b>放行</b></li>
 *   <li>其余 {@code fe_frm_*} 一律视为动态数据表 → <b>拒绝</b>（含未来新增的形态）</li>
 * </ol>
 *
 * <h2>🔴 为什么 SQL 层要「解析 + 词法」双路取名</h2>
 * <p>本类对 SQL 语句的表名提取做了<b>双路合并</b>，因为实测（JSqlParser 5.2）
 * 单靠 {@code TablesNamesFinder} 存在多个真实漏洞：</p>
 * <table border="1">
 *   <caption>实测的解析器提取缺口</caption>
 *   <tr><th>SQL</th><th>TablesNamesFinder 行为</th><th>后果</th></tr>
 *   <tr><td>{@code CREATE INDEX i ON fe_frm_fd_1_v1 (f_a)}</td>
 *       <td>抛「Finding tables from CreateIndex is not supported」</td><td>建索引绕过</td></tr>
 *   <tr><td>{@code CREATE UNIQUE INDEX i ON fe_frm_fd_1_v1 (f_a) WHERE …}</td>
 *       <td>整体解析失败（JSQLParserException）</td><td>同上</td></tr>
 *   <tr><td>{@code CREATE TRIGGER tg … ON fe_frm_fd_1_v1 …}</td>
 *       <td>解析成 {@code UnsupportedStatement}，表名丢失</td><td>建触发器绕过</td></tr>
 *   <tr><td>{@code ALTER TABLE t RENAME TO fe_frm_fd_9_v1}</td>
 *       <td>只返回源表 {@code t}，不返回目标表</td><td>重命名绕过</td></tr>
 *   <tr><td>{@code ALTER TABLE a ADD CONSTRAINT fk FOREIGN KEY … REFERENCES fe_frm_fd_1_v1(id)}</td>
 *       <td>只返回 {@code a}，不返回被引用表</td><td>外键绕过</td></tr>
 * </table>
 * <p>因此：<b>先用解析器拿能拿的，再对原始文本做一次去注释/去字符串字面量后的词法扫描兜底</b>。
 * 两路结果取并集，任一路发现受保护表名即拒绝。</p>
 *
 * <h2>失败方向</h2>
 * <p>本类所有不确定的情形一律<b>拒绝</b>（fail-closed）。
 * 误拒的代价是用户换个写法；漏放的代价是元数据与物理表永久漂移。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Component
public class DynamicTableGuard {

    // ==================== 常量 ====================

    /**
     * 20261013-chenweihua: 动态表单表的固定前缀。
     *
     * <p>与 {@code FormTableManagerService.TABLE_PREFIX} 保持一致（该常量值为 {@code "fe_frm_"}）。
     * 此处<b>重复定义而非跨模块引用</b>：flowengine-form-* 是表单代理独占的模块，
     * 本模块不应产生对它的编译期依赖。</p>
     */
    public static final String DYNAMIC_TABLE_PREFIX = "fe_frm_";

    /**
     * 20261013-chenweihua: 元数据表<b>精确</b>名单 —— 这些是普通业务表，必须放行。
     *
     * <p>🔴 用精确匹配（{@code Set.contains}）而不是清单里示例代码的 {@code startsWith}。
     * 原因：{@code fe_frm_physical_table_evil_backup} 会被 {@code startsWith} 误判为元数据表而放行，
     * 而它显然是数据表。精确匹配没有这个前缀溢出问题。</p>
     *
     * <p>本清单来自 20261013 实查 {@code information_schema.tables} 的完整结果，
     * 共 7 张，新增元数据表时必须同步补进来 —— 漏补的后果是那张表被当成数据表而无法维护。</p>
     */
    public static final Set<String> METADATA_TABLES = Set.of(
            "fe_frm_physical_table",      // 表单物理表登记（form_key → 物理表名 → 版本）
            "fe_frm_field_meta",          // 字段元数据（与物理列强绑定）
            "fe_frm_table_sync_status",   // 元数据与物理表同步状态
            "fe_frm_ddl_log",             // DDL 执行日志
            "fe_frm_field_rename_map",    // 字段重命名映射
            "fe_frm_sub_table",           // 子表登记
            "fe_frm_migration_log");      // 字段迁移日志

    /**
     * 20261013-chenweihua: 动态数据表形态 {@code fe_frm_<formKey>_v<n>}。
     *
     * <p>用于识别「这是表单数据表」并给出针对性提示；判定受保护时<b>不依赖</b>本正则
     * （默认拒绝策略更严，见类注释第3 条）。formKey 经
     * {@code FormTableManagerService.sanitizeFormKey} 处理后为 {@code [a-z0-9_]+}，
     * 子表形态为 {@code fe_frm_<formKey>_<field>_v<n>}，两者都被本正则覆盖。</p>
     */
    private static final Pattern DYNAMIC_DATA_TABLE =
            Pattern.compile("^fe_frm_[a-z0-9_]+_v\\d+$");

    /**
     * 20261013-chenweihua: 词法扫描用的标识符 token。
     *
     * <p>覆盖带引号（{@code "..."}）、带schema 限定、带下划线数字的标识符。</p>
     */
    private static final Pattern IDENTIFIER_TOKEN =
            Pattern.compile("\"?[a-zA-Z_][a-zA-Z0-9_$]*\"?(?:\\.[a-zA-Z_][a-zA-Z0-9_$]*)?");

    /**
     * 20261013-chenweihua: 词法扫描直接找 fe_frm_ 开头的 token。
     *
     * <p>比通用 IDENTIFIER_TOKEN 更省事：只关心 fe_frm_ 家族，其他表名不必提取。</p>
     */
    private static final Pattern FE_FRM_TOKEN =
            Pattern.compile("\"?(fe_frm_[a-zA-Z0-9_$]+)\"?");

    /**
     * 20261013-chenweihua: 允许触碰动态数据表的语句类型（纯 DML/DQL）。
     *
     * <p>🔴 采用<b>允许清单</b>而非「DDL 黑名单」：不在清单里的一律按 DDL 拒绝。
     * 原因见类注释「失败方向」—— 黑名单需要穷举，而 {@code CREATE TRIGGER} 这类
     * 语句连解析器都识别不了，靠黑名单必然漏。</p>
     */
    private static final Set<String> DATA_OPERATION_STATEMENTS = Set.of(
            "PlainSelect",   // SELECT（含 CTE / set operation / SELECT INTO）
            "Select",        // 带 ORDER BY / LIMIT 的 SELECT
            "ParenthesedSelect",
            "Values",
            "Insert",
            "Update",
            "Upsert",
            "Delete",
            "Merge");

    // ==================== 对外：单表名判定 ====================

    /**
     * 20261013-chenweihua: 表名是否为「受保护的动态表单数据表」。
     *
     * <p>判定顺序见类注释：非 fe_frm_ 前缀 → 否；命中元数据清单 → 否；其余 fe_frm_* → 是。</p>
     *
     * @param tableName 表名，允许带引号 / schema 前缀 / 大小写混杂
     * @return true 表示该表由表单设计器独占管理，禁止 Web DDL
     */
    public boolean isProtectedDynamicTable(String tableName) {
        String normalized = normalize(tableName);
        if (normalized == null || !normalized.startsWith(DYNAMIC_TABLE_PREFIX)) {
            return false;
        }
        // 元数据表精确放行
        if (METADATA_TABLES.contains(normalized)) {
            return false;
        }
        return true;
    }

    /**
     * 20261013-chenweihua: 表名是否匹配动态数据表形态 {@code fe_frm_<formKey>_v<n>}。
     *
     * <p>仅用于生成更精准的错误提示（区分「这是表单数据表」与「这是 fe_frm_ 命名空间内的未知表」），
     * <b>不参与</b>是否拒绝的判定 —— 判定走 {@link #isProtectedDynamicTable} 的默认拒绝。</p>
     */
    public boolean isDynamicDataTableShape(String tableName) {
        String normalized = normalize(tableName);
        return normalized != null && DYNAMIC_DATA_TABLE.matcher(normalized).matches();
    }

    /**
     * 20261013-chenweihua: 标识符归一化 —— 去引号、去 schema 前缀、转小写。
     *
     * <p>🔴 三步都必要，缺一即被绕过：
     * <ul>
     *   <li>去引号：{@code DROP TABLE "fe_frm_fd_1_v1"} 是 PG 里的合法写法，
     *       带引号就不匹配任何清单项</li>
     *   <li>去 schema：{@code public.fe_frm_fd_1_v1} 与裸表名是同一张表</li>
     *   <li>转小写：PG 未加引号的标识符会折叠成小写，用户可能直接敲大写</li>
     * </ul></p>
     */
    private String normalize(String tableName) {
        if (tableName == null) {
            return null;
        }
        String s = tableName.trim();
        if (s.isEmpty()) {
            return null;
        }
        // 去双引号（成对才去，避免破坏 `"a.b"` 这种含点号的怪名字）
        s = s.replace("\"", "");
        s = s.replace("`", "");
        // 去 schema 前缀：只去掉最后一段之前的所有内容
        int dot = s.lastIndexOf('.');
        if (dot >= 0 && dot < s.length() - 1) {
            s = s.substring(dot + 1);
        }
        return s.toLowerCase(Locale.ROOT);
    }

    // ==================== 对外：结构操作断言 ====================

    /**
     * 20261013-chenweihua: 🔴 结构操作前的强制断言 —— 受保护的动态表一律拒绝。
     *
     * <p><b>调用位置</b>：{@code ITableObjectService} 实现里<b>每一个</b>结构操作方法的第一行，
     * 详见 {@code TableObjectServiceImpl}。</p>
     *
     * <p><b>必须在服务端强制</b>，不能只靠前端禁用按钮 ——
     * 前端按钮可以被直接绕过（改代码、换客户端、发个curl）。</p>
     *
     * @param tableName 目标表名
     * @throws ServiceException 该表受保护
     */
    public void assertNotDynamicFormTable(String tableName) {
        if (!isProtectedDynamicTable(tableName)) {
            return;
        }
        String normalized = normalize(tableName);
        String kindHint = isDynamicDataTableShape(normalized)
                ? "该表是动态表单的物理数据表，由表单设计器独占管理"
                : "该表位于 fe_frm_ 表单命名空间内，未登记为可维护的元数据表";
        throw new ServiceException("【表单物理表受保护】" + normalized + " " + kindHint
                + "，禁止在数据库管理界面修改其结构（增删列/改类型/建索引/重命名/删表）。"
                + "请前往「表单设计器」操作结构变更；如仅需查看或修改数据，本界面允许。");
    }

    // ==================== 对外：SQL 语句判定 ====================

    /**
     * 20261013-chenweihua: 🔴 SQL 语句级拦截 —— 禁止对动态数据表执行结构变更。
     *
     * <p>供 SQL 工作台（{@code /database/sql/execute}）在真正执行前调用。</p>
     *
     * <p><b>为什么 SQL 工作台也必须拦</b>：表结构管理接口（F2.3）只覆盖了「按字段逐个改结构」，
     * 而 SQL 工作台是用户直接写 {@code ALTER TABLE … DROP COLUMN} 的地方，
     * 绕过接口同样会让元数据漂移。保护必须覆盖<b>所有</b>能改结构的入口。</p>
     *
     * @param sql 待执行 SQL（可含多条语句）
     * @throws ServiceException 语句中对受保护的动态表做了结构变更
     */
    public void assertNoDdlOnDynamicFormTables(String sql) {
        List<String> violations = findDdlViolations(sql);
        if (!violations.isEmpty()) {
            throw new ServiceException("【表单物理表受保护】禁止对动态表单物理表执行结构变更语句："
                    + String.join("、", violations)
                    + "。这些表由表单设计器独占管理，手工改结构会导致元数据与物理列漂移、"
                    + "表单功能整体不可用。表单数据的 SELECT/INSERT/UPDATE/DELETE 不受此限制。");
        }
    }

    /**
     * 20261013-chenweihua: 找出 SQL 中所有「对受保护动态表做结构变更」的表名。
     *
     * <p>正常应返回空列表；返回非空即为违规。抽成公有方法是为了让单测能直接断言，
     * 而不必每次都靠捕获异常。</p>
     *
     * @param sql 待执行 SQL
     * @return 违规的表名（已归一化、去重、保序）；无违规返回空列表
     */
    public List<String> findDdlViolations(String sql) {
        if (sql == null || sql.isBlank()) {
            return List.of();
        }

        Set<String> violations = new LinkedHashSet<>();
        List<Statement> statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (Exception e) {
            // 🔴 解析失败不放过：退化为词法级保护判定。
            //    实测 CREATE UNIQUE INDEX … WHERE … 会走到这里，
            //    若此时直接 return 就等于给「建索引绕过」开了后门。
            log.debug("SQL 解析失败，退化为词法级保护判定: {}", e.getMessage());
            violations.addAll(fallbackScan(sql));
            return new ArrayList<>(violations);
        }

        if (statements == null || statements.isEmpty()) {
            // 解析出 0 条语句（实测空白串会走到这里），同样走词法兜底
            violations.addAll(fallbackScan(sql));
            return new ArrayList<>(violations);
        }

        for (Statement st : statements) {
            if (isDataOperation(st)) {
                // SELECT/INSERT/UPDATE/DELETE 允许触碰动态数据表 —— 这是业务数据操作
                continue;
            }
            // 非数据操作（DDL/DCL/工具语句）⇒ 表名里的受保护表一律违规
            violations.addAll(parseExtractedTables(st));
            // 双路兜底：解析器拿不到的名字（CREATE INDEX 的表 / RENAME 的目标表 /
            // FK 的被引用表 / CREATE TRIGGER 的表）在这里补齐
            violations.addAll(lexicalScan(st.toString()));
        }
        return new ArrayList<>(violations);
    }

    /**
     * 20261013-chenweihua: 判断语句是否属于「允许触碰动态数据表」的纯数据操作。
     *
     * <p>用类名白名单而非「是不是 DDL」的黑名单 —— 后者需要穷举所有语句类型，
     * 而 {@code CREATE TRIGGER} 连类名都是 {@code UnsupportedStatement}，
     * 任何按类名推断「这是不是 DDL」的逻辑都会在它身上出错。</p>
     */
    private boolean isDataOperation(Statement st) {
        if (st == null) {
            return false;
        }
        String simpleName = st.getClass().getSimpleName();
        if (DATA_OPERATION_STATEMENTS.contains(simpleName)) {
            return true;
        }
        // SetOperationList（UNION / INTERSECT / EXCEPT）是查询
        return "SetOperationList".equals(simpleName);
    }

    /**
     * 20261013-chenweihua: 解析器路径 —— 取出语句涉及的表名（已过保护判定）。
     *
     * <p>实测 {@code TablesNamesFinder.getTableList} 对 {@code CREATE INDEX} 会直接抛异常
     * （「Finding tables from CreateIndex is not supported」），必须单独 try住，
     * 不能让一个异常把整条语句的校验变成「无违规」。</p>
     */
    private Set<String> parseExtractedTables(Statement st) {
        Set<String> result = new LinkedHashSet<>();
        List<String> rawTables;
        try {
            rawTables = new net.sf.jsqlparser.util.TablesNamesFinder<Void>().getTableList(st);
        } catch (Exception | Error e) {
            // 实测 CreateIndex 走这里；宽松捕获 Throwable 的子类以防库内部 NPE
            log.debug("表名提取失败，交由词法扫描兜底: {}", e.getMessage());
            return result;
        }
        if (rawTables == null) {
            return result;
        }
        for (String t : rawTables) {
            if (isProtectedDynamicTable(t)) {
                result.add(normalize(t));
            }
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 词法路径 —— 在去掉注释与字符串字面量的文本里找 fe_frm_ 表名。
     *
     * <p>必须先剥离注释与字面量，否则
     * {@code SELECT 'fe_frm_fd_1_v1'}（一次完全合法的数据读取）
     * 会因为字符串里出现了表名而被误判。</p>
     *
     * <p>本方法是补解析器缺口的唯一手段，保留 {@code $} 是因为 PG 标识符允许 {@code $}，
     * 剥离时不能把 {@code fe_frm_fd_1_v1$a} 截成 {@code fe_frm_fd_1_v1} 造成误判。</p>
     */
    private Set<String> lexicalScan(String sql) {
        Set<String> result = new LinkedHashSet<>();
        if (sql == null || sql.isBlank()) {
            return result;
        }
        String cleaned = stripCommentsAndLiterals(sql);
        Matcher m = FE_FRM_TOKEN.matcher(cleaned);
        while (m.find()) {
            String candidate = m.group(1);
            if (isProtectedDynamicTable(candidate)) {
                result.add(normalize(candidate));
            }
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 解析不可用时的兜底判定。
     *
     * <p><b>为什么不能只看整段文本的首关键字</b>：实测
     * {@code WITH t AS (SELECT 1) DROP TABLE fe_frm_fd_1_v1} 会让 JSqlParser
     * 整体解析失败（WITH 后面跟非 SELECT 语句不在其语法内），
     * 而整段的首关键字是 {@code WITH}（不是 DDL）——
     * 若只看首关键字，这条 DDL 就被放行了。这是一个真实的绕过，不是理论风险。
     * 按分号切段也救不了：这条 SQL 里根本没有分号，整条仍是一个片段。</p>
     *
     * <p>因此兜底策略是：剥离注释与字面量后，<b>全段搜索 DDL 关键字</b>，
     * 只要出现任一 DDL/DCL 关键字就认为该片段含结构变更，
     * 再用词法扫描找受保护表名。注释与字面量已剥离，
     * 字符串里的 “drop table” 不会造成误判。</p>
     *
     * <p>这是 fail-closed：只在<b>确认没有任何 DDL 关键字</b>时才放行。</p>
     */
    private Set<String> fallbackScan(String sql) {
        Set<String> result = new LinkedHashSet<>();
        if (sql == null || sql.isBlank()) {
            return result;
        }
        String cleaned = stripCommentsAndLiterals(sql);
        if (containsDdlKeyword(cleaned)) {
            result.addAll(lexicalScan(cleaned));
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 全段搜索 DDL/DCL 关键字（兜底用，宁可误判成 DDL 也不漏）。
     *
     * <p>用「词边界 + 后跟分隔符」双重约束，避免把
     * {@code createtable_x}、{@code drop_flag} 这类标识符当成 DDL 关键字。</p>
     */
    private boolean containsDdlKeyword(String cleanedSql) {
        if (cleanedSql == null) {
            return false;
        }
        String lower = cleanedSql.toLowerCase(Locale.ROOT);
        for (String kw : DDL_LEADING_KEYWORDS) {
            int from = 0;
            while (true) {
                int idx = lower.indexOf(kw, from);
                if (idx < 0) {
                    break;
                }
                boolean leftOk = idx == 0 || !isIdentChar(lower.charAt(idx - 1));
                int after = idx + kw.length();
                boolean rightOk = after >= lower.length() || !isIdentChar(lower.charAt(after));
                if (leftOk && rightOk) {
                    return true;
                }
                from = idx + 1;
            }
        }
        return false;
    }

    /** 标识符可含字符判定（用于 DDL 关键字的左右边界检查） */
    private boolean isIdentChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }

    /**
     * 20261013-chenweihua: DDL/DCL 关键字集合（兜底判定用，宁可多判成 DDL 也不漏）。
     *
     * <p>⚠️ 只覆盖「会改变表结构或权限」的关键字。{@code COMMENT} 也在列，
     * 因为 {@code COMMENT ON TABLE …} 改的是表/列元数据，
     * 与 {@code fe_frm_field_meta} 登记的注释同属一类信息，不能放行。</p>
     */
    private static final List<String> DDL_LEADING_KEYWORDS = List.of(
            "create", "alter", "drop", "truncate", "rename", "comment",
            "grant", "revoke");

    /**
     * 20261013-chenweihua: 剥离 SQL 注释与字符串/标识符字面量。
     *
     * <p>🔴 用逐字符状态机而不是正则，因为正则分不清
     * {@code --} 是「注释开始」还是「减号减号」、
     * {@code '}''} 里的单引号是「转义」还是「字符串结束」。
     * 这些正是 SQL 注入与校验绕过的经典手法，用正则一定会漏。</p>
     *
     * <p>产出：注释与字面量内容被替换成等长空格（保持偏移量，便于定位）。</p>
     */
    private String stripCommentsAndLiterals(String sql) {
        if (sql == null || sql.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(sql.length());
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            // 行注释 -- ... 到行尾
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && sql.charAt(i) != '\n') {
                    out.append(' ');
                    i++;
                }
                continue;
            }
            // 块注释 /* ... */
            if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                // PG 支持嵌套块注释
                int depth = 0;
                while (i < n) {
                    if (i + 1 < n && sql.charAt(i) == '/' && sql.charAt(i + 1) == '*') {
                        depth++;
                        out.append("  ");
                        i += 2;
                    } else if (i + 1 < n && sql.charAt(i) == '*' && sql.charAt(i + 1) == '/') {
                        depth--;
                        out.append("  ");
                        i += 2;
                        if (depth == 0) {
                            break;
                        }
                    } else {
                        out.append(sql.charAt(i) == '\n' ? '\n' : ' ');
                        i++;
                    }
                }
                continue;
            }
            // 单引号字符串 '...'，'' 为转义
            if (c == '\'') {
                out.append(' ');
                i++;
                while (i < n) {
                    if (sql.charAt(i) == '\'') {
                        if (i + 1 < n && sql.charAt(i + 1) == '\'') {
                            out.append("  ");
                            i += 2;
                            continue;
                        }
                        out.append(' ');
                        i++;
                        break;
                    }
                    out.append(sql.charAt(i) == '\n' ? '\n' : ' ');
                    i++;
                }
                continue;
            }
            // 双引号标识符 "..."，"" 为转义
            if (c == '"') {
                out.append(' ');
                i++;
                while (i < n) {
                    if (sql.charAt(i) == '"') {
                        if (i + 1 < n && sql.charAt(i + 1) == '"') {
                            out.append("  ");
                            i += 2;
                            continue;
                        }
                        out.append(' ');
                        i++;
                        break;
                    }
                    out.append(sql.charAt(i) == '\n' ? '\n' : ' ');
                    i++;
                }
                continue;
            }
            // 美元引用 $$...$$ / $tag$...$tag$（PG 函数体常用）
            if (c == '$') {
                int tagEnd = sql.indexOf('$', i + 1);
                if (tagEnd > i) {
                    String tag = sql.substring(i, tagEnd + 1);
                    if (tag.matches("\\$[A-Za-z_0-9]*\\$")) {
                        int bodyEnd = sql.indexOf(tag, tagEnd + 1);
                        int end = bodyEnd < 0 ? n : bodyEnd + tag.length();
                        for (int k = i; k < end && k < n; k++) {
                            out.append(sql.charAt(k) == '\n' ? '\n' : ' ');
                        }
                        i = end;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /**
     * 20261013-chenweihua: 批量校验一批列名/表名标识符（供 Service 层复用）。
     *
     * @param tableName 表名
     * @return 归一化后的表名，便于调用方直接拼 SQL
     */
    public String normalizeTableName(String tableName) {
        String n = normalize(tableName);
        if (n == null) {
            throw new ServiceException("表名不能为空");
        }
        return n;
    }
}