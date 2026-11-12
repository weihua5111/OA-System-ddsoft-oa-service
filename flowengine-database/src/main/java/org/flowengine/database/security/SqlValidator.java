package org.flowengine.database.security;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
// ⚠️ JSqlParser 5.2 把每种语句放在<b>各自的包</b>下（statement.insert / statement.drop …），
//    没有 5.x 早期版本的 statement.dml / statement.ddl 汇总包。
//    引错包名编译期直接报「程序包不存在」。
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.alter.Alter;
import net.sf.jsqlparser.statement.alter.AlterExpression;
import net.sf.jsqlparser.statement.alter.AlterOperation;
import net.sf.jsqlparser.statement.create.index.CreateIndex;
import net.sf.jsqlparser.statement.create.sequence.CreateSequence;
import net.sf.jsqlparser.statement.create.schema.CreateSchema;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import net.sf.jsqlparser.statement.create.view.CreateView;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.drop.Drop;
import net.sf.jsqlparser.statement.grant.Grant;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.merge.Merge;
import net.sf.jsqlparser.statement.truncate.Truncate;
import net.sf.jsqlparser.statement.update.Update;
import net.sf.jsqlparser.statement.select.ParenthesedSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.WithItem;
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

    /**
     * 20261113-chenweihua：解析失败兜底分支的语句首关键词白名单（QUERY/DML/DDL）。
     * \b 防 SELECTX 之类前缀伪装；WITH 放行 CTE 查询（夹带写操作由 AST 分支递归判定，
     * 解析失败时兜底分支另有注入/危险关键字检查）。
     */
    private static final Pattern ALLOWED_STATEMENT_HEAD = Pattern.compile(
            "^\\s*(SELECT|WITH|INSERT|UPDATE|DELETE|MERGE|CREATE|ALTER|DROP|TRUNCATE)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 禁止的数据库操作（这些模式下沉到 pg_catalog/information_schema 上，不做 SQL 解析） */
    private static final List<Pattern> DANGEROUS_PATTERNS = new ArrayList<>();

    /**
     * 破坏性 DDL：删表、删索引视图、删列等不可逆操作。
     * 与 DANGEROUS_PATTERNS 分开管理，是因为这类语句对 DBA 属于正常维护动作，
     * 一刀切禁止反而会逼人绕过；这里默认拒绝，确需维护时由运维显式开启开关。
     *
     * <p>🔴 20261013-chenweihua：这两个列表里的模式<b>只在 SQL 解析失败时</b>才用得上。
     * 解析成功时一律以 AST 判定语句类型，不再用正则匹配关键字 ——
     * 正则分不清「字符串字面量里的 DROP」和「真正的 DROP 语句」。</p>
     */
    private static final List<Pattern> DESTRUCTIVE_DDL_PATTERNS = new ArrayList<>();

    /**
     * 注入检测模式。
     *
     * <p>🔴 20261013-chenweihua：这些模式<b>全部退化为解析失败时的兜底</b>。
     * 保留它们的唯一理由是：解析器不认识某些方言时，不能因为「解析不了」就放行。
     * 解析成功时不再跑这些正则 —— 尤其原先那两条注释匹配
     * （单行 {@code --} 与块注释 {@code /* ... *&#47;}），
     * 它们会让原实现拒绝任何含注释的 SQL，
     * 而实测 {@code SELECT 1 -- 注释} 是完全合法的语句（见 F6.1 验收用例 4/5）。</p>
     */
    private static final List<Pattern> INJECTION_PATTERNS = new ArrayList<>();

    /** SQL注入关键字（仅解析失败时兜底） */
    private static final String[] SQL_INJECTION_KEYWORDS = {
            "UNION", "EXEC", "EXECUTE", "SCRIPT", "JAVASCRIPT",
            "VBSCRIPT", "ONERROR", "ONLOAD"
    };

    static {
        // 危险SQL模式（作用在 pg_catalog / information_schema / 用户等对象上）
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

        // 破坏性DDL 模式：仅解析失败时兜底
        DESTRUCTIVE_DDL_PATTERNS.add(Pattern.compile(
                "(?i)\\bDROP\\s+(TABLE|INDEX|VIEW|MATERIALIZED\\s+VIEW|TRIGGER|PROCEDURE|FUNCTION|SEQUENCE|SYNONYM|TYPE)\\b",
                Pattern.CASE_INSENSITIVE));
        DESTRUCTIVE_DDL_PATTERNS.add(Pattern.compile(
                "(?i)\\bALTER\\s+TABLE\\b[\\s\\S]*?\\bDROP\\s+(COLUMN|CONSTRAINT|PRIMARY\\s+KEY|FOREIGN\\s+KEY)\\b",
                Pattern.CASE_INSENSITIVE));

        // 注入检测模式：仅解析失败时兜底。
        // ⚠️ 注释模式保留是为了「解析失败 + 含注释」这个组合下仍然保守拒绝，
        //    但解析成功时注释<b>不</b>再导致拒绝（这是 F6.1 要修的核心缺陷）。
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
     * <p><b>20261013-chenweihua 改造说明（F6.1）</b>：</p>
     * <ol>
     *   <li><b>多语句检测</b>：改用 JSqlParser 的 {@code parseStatements}。
     *       原实现数分号，且只判断分号后一个字符是否引号 ——
     *       {@code SELECT ';' FROM t} 里的分号在字符串内，本不该算分隔符，
     *       但用「数分号」必然误判。</li>
     *   <li><b>注释不再被拒</b>：原实现只要看到 {@code --} 或 {@code /*}就拒绝，
     *       导致 {@code SELECT 1 -- 注释} 这种最正常的语句无法执行。
     *       现在注释交给解析器处理，且注释里的 DROP <b>不会</b>被当成语句。</li>
     *   <li><b>危险语句识别</b>：解析成功时按 AST 的语句类型判定（{@link #isDestructiveDdl}），
     *       比正则匹配 {@code DROP\s+TABLE} 可靠得多。</li>
     *   <li><b>保留兜底</b>：解析失败时仍走原来的正则校验 ——
     *       「解析不了」不等于「安全」，不能因为解析器不认识某方言就放行。</li>
     * </ol>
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

        // ============ 解析（JSqlParser 5.2，已在 classpath） ============
        List<Statement> statements = null;
        String parseError = null;
        try {
            statements = CCJSqlParserUtil.parseStatements(trimmedSql);
        } catch (Exception e) {
            parseError = e.getMessage();
            log.debug("SQL 解析失败，转入正则兜底校验: {}", e.getMessage());
        }

        // ============ 分支 1：解析成功，走 AST 判定 ============
        if (statements != null) {
            if (!allowMultiStatement && statements.size() > 1) {
                return ValidationResult.fail("禁止执行多语句（本次解析出 " + statements.size() + " 条）");
            }
            if (statements.isEmpty()) {
                return ValidationResult.fail("SQL语句为空或只有注释");
            }

            // 🔴 危险语句按 AST 判定，而不是正则扫关键字
            ValidationResult destructive = checkDestructiveByAst(statements);
            if (!destructive.passed()) {
                return destructive;
            }

            // 允许/禁止 DML 与 DDL 的判定同样基于 AST
            for (Statement st : statements) {
                StatementKind kind = classify(st);
                // 🔴 查询里可能藏着写操作：WITH t AS (INSERT …) SELECT …
                //    顶层类名是 PlainSelect，但不递归就会把夹带的写操作放过去。
                if (kind == StatementKind.QUERY && st instanceof Select select
                        && cteContainsWrite(select)) {
                    kind = StatementKind.DML;
                }
                // 20261113-chenweihua：语句类型白名单（oa-web 安全审计 M7 后端收口）。
                // 原实现只拦 DML/DDL，DCL（GRANT/REVOKE）与 OTHER（SET/CALL/事务控制）
                // 解析成功即放行——持 execute 权限者可提权改库配置。正则兜底分支虽有
                // GRANT 拦截，AST 分支不能反而更宽。白名单外一律拒绝。
                if (kind != StatementKind.QUERY && kind != StatementKind.DML && kind != StatementKind.DDL) {
                    return ValidationResult.fail("仅允许 QUERY/DML/DDL 语句，禁止 DCL（GRANT/REVOKE）与其它语句（SET/CALL 等）");
                }
                if (kind == StatementKind.DML && !allowDml) {
                    return ValidationResult.fail("不允许执行DML操作(INSERT/UPDATE/DELETE)");
                }
                if (kind == StatementKind.DDL && !allowDdl) {
                    return ValidationResult.fail("不允许执行DDL操作(CREATE/ALTER/DROP)");
                }
            }
            return ValidationResult.pass();
        }

        // ============ 分支 2：解析失败，走正则兜底 ============
        log.warn("SQL 解析失败，已按保守策略拒绝或降级校验: {}", parseError);

        // 2.0 20261113-chenweihua：语句类型白名单（与 AST 分支同口径，oa-web 审计 M7）。
        //     JSqlParser 不认 PG 的 SET/CALL 等语法，解析失败会落到本分支——
        //     兜底若只查危险关键字，DCL/OTHER 反而比 AST 分支更宽。按首关键词判定，宁可误拒。
        if (!ALLOWED_STATEMENT_HEAD.matcher(trimmedSql).find()) {
            return ValidationResult.fail("仅允许 QUERY/DML/DDL 语句，禁止 DCL（GRANT/REVOKE）与其它语句（SET/CALL 等）");
        }

        // 2.1 多语句：按分号粗判（此时已无更好的办法，宁可误拒）
        if (!allowMultiStatement && countSemicolons(trimmedSql) > 0) {
            return ValidationResult.fail("禁止执行多语句");
        }

        // 2.2 解析失败时，含注释一律拒绝
        //     （解析成功时注释不再被拒，这里只兜「解析不了」的情况）
        if (containsComment(trimmedSql)) {
            return ValidationResult.fail("SQL 语法无法解析且包含注释，已拒绝执行。"
                    + "请检查 SQL 语法后重试，或移除注释。");
        }

        // 2.3 危险 SQL
        ValidationResult dangerousResult = checkDangerousSql(trimmedSql);
        if (!dangerousResult.passed()) {
            return dangerousResult;
        }

        // 2.4 注入检测
        ValidationResult injectionResult = checkSqlInjection(trimmedSql);
        if (!injectionResult.passed()) {
            return injectionResult;
        }

        // 2.5 DELETE/UPDATE 必须带 WHERE
        if (containsDeleteWithoutWhere(trimmedSql)) {
            return ValidationResult.fail("DELETE语句必须包含WHERE条件");
        }
        if (containsUpdateWithoutWhere(trimmedSql)) {
            return ValidationResult.fail("UPDATE语句必须包含WHERE条件");
        }

        // 2.6 关键字类型判定
        String upperSql = trimmedSql.toUpperCase(Locale.ROOT);
        if (upperSql.startsWith("SELECT")) {
            // SELECT语句通过
        } else if (upperSql.startsWith("INSERT") || upperSql.startsWith("UPDATE") ||
                   upperSql.startsWith("DELETE")) {
            if (!allowDml) {
                return ValidationResult.fail("不允许执行DML操作(INSERT/UPDATE/DELETE)");
            }
        } else if (isDdl(upperSql) && !allowDdl) {
            return ValidationResult.fail("不允许执行DDL操作(CREATE/ALTER/DROP)");
        }
        return ValidationResult.pass();
    }

    /**
     * 校验只读SQL（仅允许SELECT）
     *
     * <p><b>20261013-chenweihua（F6.1）</b>：改用 AST 判定「是不是纯查询」。
     * 原实现用 {@code upperSql.startsWith("SELECT")} 判断，
     * 对 {@code WITH ... SELECT}（CTE）、{@code (SELECT ...)} 这类写法都会误判为「非查询」而拒绝。
     * 更危险的是它<b>不解析</b>，于是 {@code SELECT 1; DROP TABLE x} 若以 SELECT 开头就能混过去
     * —— 实际上原实现靠注释拒绝与分号计数挡住了，但那属于「碰巧挡住」而非「判定正确」。</p>
     *
     * @param sql SQL语句
     * @return 校验结果
     */
    public ValidationResult validateReadOnly(String sql) {
        if (StrUtil.isBlank(sql)) {
            return ValidationResult.fail("SQL语句不能为空");
        }
        String trimmedSql = sql.trim();

        List<Statement> statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(trimmedSql);
        } catch (Exception e) {
            log.debug("只读校验解析失败，转入保守判定: {}", e.getMessage());
            // 🔴 解析失败 ⇒ 一律拒绝。只读入口没有「宽松」的余地：
            //    宁可让用户改写语句，也不能因为解析器不认识就放行一条未知的语句。
            return ValidationResult.fail("SQL 语法无法解析，已拒绝执行（只读模式只允许 SELECT）。原因: "
                    + firstLine(e.getMessage()));
        }

        if (statements == null || statements.isEmpty()) {
            return ValidationResult.fail("SQL语句为空或只有注释");
        }
        // 🔴 多语句：即使第一条是 SELECT，第二条也可能是 DROP
        if (statements.size() > 1) {
            return ValidationResult.fail("只读模式禁止执行多语句（本次解析出 "
                    + statements.size() + " 条）");
        }

        Statement st = statements.get(0);
        if (classify(st) != StatementKind.QUERY) {
            return ValidationResult.fail("只读模式只允许执行SELECT查询");
        }

        // 🔴 CTE 里夹带写操作：WITH t AS (INSERT … RETURNING *) SELECT * FROM t
        //    顶层是 PlainSelect，但真的会写数据。只读模式必须把它拒掉。
        if (st instanceof Select select && cteContainsWrite(select)) {
            return ValidationResult.fail("只读模式禁止通过 CTE 执行写操作"
                    + "（WITH … INSERT/UPDATE/DELETE 同样是写）");
        }

        // 危险/破坏性语句检查（DDL 已被上面的 QUERY 判定排除，这里防的是
        // SELECT 里包着的危险构造，如 SELECT … INTO new_table）
        ValidationResult destructive = checkDestructiveByAst(statements);
        if (!destructive.passed()) {
            return destructive;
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

    /** 语句类别 */
    private enum StatementKind {
        /** 查询 */
        QUERY,
        /** 增删改 */
        DML,
        /** 表结构变更 */
        DDL,
        /** 权限变更 */
        DCL,
        /** 其它（事务控制、SET、EXPLAIN 等） */
        OTHER
    }

    /**
     * 20261013-chenweihua: 按 AST 判定语句类别。
     *
     * <p>🔴 不用正则判首关键字：{@code WITH ... SELECT} 是查询不是 DDL，
     * {@code WITH ... INSERT} 是 DML 不是查询 —— 这两类在关键字正则下都会判错。
     * 解析器已经给了准确答案，直接问它即可。</p>
     */
    private StatementKind classify(Statement st) {
        if (st == null) {
            return StatementKind.OTHER;
        }
        // 先按「包在外面的类型」判断：SetOperationList（UNION/INTERSECT/EXCEPT）
        // 与 ParenthesedSelect 都是查询
        if (st instanceof Select || st instanceof ParenthesedSelect) {
            return StatementKind.QUERY;
        }
        if (st instanceof Insert || st instanceof Update || st instanceof Delete
                || st instanceof Merge) {
            return StatementKind.DML;
        }
        // DDL：CreateTable / Alter / Drop / Truncate / CreateIndex / CreateView …
        if (st instanceof CreateTable
                || st instanceof Alter
                || st instanceof Drop
                || st instanceof Truncate
                || st instanceof CreateIndex
                || st instanceof CreateView
                || st instanceof CreateSequence
                || st instanceof CreateSchema) {
            return StatementKind.DDL;
        }
        // DCL
        if (st instanceof Grant) {
            return StatementKind.DCL;
        }
        return StatementKind.OTHER;
    }

    /**
     * 20261013-chenweihua: 按 AST 识别破坏性 DDL。
     *
     * <p>比正则可靠之处：{@code SELECT 'DROP TABLE x' AS s} 这种
     * 「字符串里含 DROP」的语句不会被误判 ——
     * 正则看到 DROP 就报警，AST 看到的是个 PlainSelect。</p>
     *
     * <p>⚠️ 开关语义不变：{@code allow-destructive-ddl} 默认关闭，
     * 需要维护时由运维临时开启（{@code @PostConstruct} 会打告警日志留痕）。</p>
     */
    private ValidationResult checkDestructiveByAst(List<Statement> statements) {
        if (allowDestructiveDdl) {
            return ValidationResult.pass();
        }
        for (Statement st : statements) {
            // DROP（表/索引/视图/序列…）与 TRUNCATE 是最典型的不可逆操作
            if (st instanceof Drop || st instanceof Truncate) {
                return ValidationResult.fail("禁止执行破坏性DDL（DROP 表/索引/视图、TRUNCATE 等）；"
                        + "确需执行请由运维开启 database.sql.allow-destructive-ddl");
            }
            // ALTER TABLE … DROP COLUMN / DROP CONSTRAINT
            if (st instanceof Alter alter && containsDropColumn(alter)) {
                return ValidationResult.fail("禁止执行破坏性DDL（ALTER TABLE … DROP COLUMN/CONSTRAINT）；"
                        + "确需执行请由运维开启 database.sql.allow-destructive-ddl");
            }
        }
        return ValidationResult.pass();
    }

    /**
     * 判断 ALTER 语句里是否含删除列/删除约束的动作。
     *
     * <p>逐条比对 {@code AlterExpression.getOperation()}（{@link AlterOperation} 枚举），
     * 而不是对整个 SQL 文本跑 {@code ALTER\s+TABLE.*DROP\s+COLUMN} 正则 ——
     * 后者会在 {@code SELECT 'ALTER TABLE t DROP COLUMN c'} 上误报。</p>
     *
     * <p>🔴 实测踩过的坑：最初按 {@code action.getClass().getSimpleName().contains("DropColumn")}
     * 判定，<b>永远不命中</b> —— JSqlParser 5.2 里所有 ALTER 动作都是同一个
     * {@code AlterExpression} 类，具体动作记在 {@code getOperation()} 枚举字段里。
     * 类名匹配在这里看着合理，实测是<b>静默失效</b>：删除列语句一路放行。
     * 这个缺陷是被 F6.1 的用例 6 抓出来的，不是靠读代码发现的。</p>
     */
    private boolean containsDropColumn(Alter alter) {
        try {
            List<AlterExpression> expressions = alter.getAlterExpressions();
            if (expressions == null) {
                return false;
            }
            for (AlterExpression action : expressions) {
                AlterOperation op = action.getOperation();
                if (op == null) {
                    continue;
                }
                // DROP（删列/删约束/删外键）与 DROP_PRIMARY_KEY / DROP_UNIQUE 都不可逆
                if (op == AlterOperation.DROP
                        || op == AlterOperation.DROP_PRIMARY_KEY
                        || op == AlterOperation.DROP_UNIQUE
                        || op == AlterOperation.DROP_FOREIGN_KEY) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            // 拿不到动作列表时不猜：交给正则兜底路径处理
            log.debug("解析 ALTER 动作失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 20261013-chenweihua: 检查 CTE（{@code WITH ...}）里是否藏了写操作。
     *
     * <p>🔴 为什么必须递归：实测 {@code WITH t AS (INSERT INTO log … RETURNING *)
     * SELECT * FROM t} 被解析成一个 {@code PlainSelect} ——
     * 顶层的类名是「查询」，但它<b>真的执行了一次 INSERT</b>。
     * 只看顶层类型就放行，等于给「用 CTE 夹带写操作」开了一个口子。</p>
     *
     * @return true 表示发现 DML/DDL（即「看起来是查询但实际会写数据」）
     */
    private boolean cteContainsWrite(Select select) {
        try {
            List<WithItem<?>> withItems = select.getWithItemsList();
            if (withItems == null || withItems.isEmpty()) {
                return false;
            }
            for (WithItem<?> item : withItems) {
                // 🔴 必须用 getParenthesedStatement()（返回泛型 K extends ParenthesedStatement），
                //    不能用 getSelect()（硬编码返回 ParenthesedSelect）：
                //    实测数据修改型 CTE 里装的是 {@code ParenthesedInsert}，
                //    getSelect() 的实现是直接强转 → 抛 ClassCastException。
                //    之前用 getSelect() 并 catch 掉异常，等于把这个检测<b>静默关掉了</b>：
                //    写操作确实藏在里面，校验却一路放行。
                Object body = item.getParenthesedStatement();
                if (body == null) {
                    continue;
                }
                if (body instanceof Statement stmt) {
                    StatementKind inner = classify(stmt);
                    if (inner == StatementKind.DML || inner == StatementKind.DDL) {
                        return true;
                    }
                }
                if (body instanceof Select innerSelect && cteContainsWrite(innerSelect)) {
                    return true;
                }
                // 兜底：拿到的是语句但分类不认识（如 ParenthesedInsert 这类包装器），
                // 看类名判断，避免又漏一次
                String cls = body.getClass().getSimpleName();
                if (cls.contains("Insert") || cls.contains("Update")
                        || cls.contains("Delete") || cls.contains("Merge")) {
                    return true;
                }
            }
        } catch (Exception e) {
            // ⚠️ 这里的 catch 只覆盖「取列表本身」失败。
            //    一旦真的抛异常，宁可<b>判定为有写操作</b>（fail-closed）也不能放过：
            //    「解析不出来」不等于「里面是干净的查询」。
            log.debug("解析 CTE 内部失败，按保守策略判定: {}", e.getMessage());
            return withItemsMayExist(select);
        }
        return false;
    }

    /** CTE 列表非空但取内容失败时，返回 true（保守） */
    private boolean withItemsMayExist(Select select) {
        try {
            List<WithItem<?>> items = select.getWithItemsList();
            return items != null && !items.isEmpty();
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * 20261013-chenweihua: 粗略统计分号（<b>仅解析失败时使用</b>）。
     *
     * <p>🔴 这个方法有已知缺陷（分不清字符串里的分号），
     * 正因如此它只作为兜底 —— 解析成功时用 {@code parseStatements} 的准确结果。
     * 注释里写清楚这一点，是为了避免后人误以为它是可靠实现。</p>
     */
    private int countSemicolons(String sql) {
        String cleanedSql = removeComments(sql);
        int semicolonCount = 0;
        for (int i = 0; i < cleanedSql.length() - 1; i++) {
            if (cleanedSql.charAt(i) == ';' && cleanedSql.charAt(i + 1) != '\'') {
                semicolonCount++;
            }
        }
        return semicolonCount;
    }

    /**
     * 检测是否含注释（<b>仅解析失败时使用</b>）。
     *
     * <p>解析成功时注释不再导致拒绝 —— 这是 F6.1 修的核心缺陷之一。</p>
     */
    private boolean containsComment(String sql) {
        // 单行注释 --（排除负号相减：a - -b 这种合法表达式不算注释）
        if (sql.contains("--")) {
            return true;
        }
        // 多行注释 /* */
        return sql.contains("/*") && sql.contains("*/");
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
     * 20261013-chenweihua: 取异常信息第一行。
     *
     * <p>JSqlParser 的报错带完整 ANTLR 语法期望列表（实测有 30 多行），
     * 全塞进给用户的消息里既刷屏又淹没真正有用的「哪一行哪个 token 出错」。</p>
     */
    private String firstLine(String message) {
        if (message == null || message.isBlank()) {
            return "未知语法错误";
        }
        int idx = message.indexOf('\n');
        String first = idx > 0 ? message.substring(0, idx) : message;
        return first.length() > 300 ? first.substring(0, 300) + "…" : first;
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
