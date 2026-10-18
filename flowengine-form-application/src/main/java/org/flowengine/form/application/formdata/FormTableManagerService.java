package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.form.domain.model.formdata.FieldLifecycle;
import org.flowengine.form.infrastructure.mapper.FrmFieldMetaMapper;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 20260723-表单物理业务表 DDL 引擎（核心）
 *
 * 职责：
 *   1. 解析 form schema（form_design.form_content JSON）
 *   2. 生成 CREATE TABLE / ADD COLUMN / DROP TABLE SQL
 *   3. 执行 DDL（带审计日志，全部经 {@link JdbcTemplateDdlExecutor} 收口）
 *   4. 维护元数据（fe_frm_physical_table + fe_frm_field_meta）
 *   5. 提供缓存（formKey+version → tableName）
 *
 * 设计要点：
 *   - DDL 在事务外执行（PostgreSQL DDL 不能回滚）
 *   - 用<b>会话级</b> pg_advisory_lock 串行化同名 formKey 的 DDL 操作，
 *     且加锁/建表/解锁全程在同一条独占连接上（20261013 修正，原注释谎称 xact_lock，
 *     而实现是直接 return true 的空壳 —— 注释与实现不符，见 acquireFormKeyLock）
 *   - 表名格式：fe_frm_<formKey>_v<version>（限长 60 + hash 后缀）
 *   - 列名格式：f_<fieldName>（限长 50）
 *   - 字段名加白名单校验，禁止 SQL 关键字
 *   - 所有 DDL 操作都写 fe_frm_ddl_log
 *   - 字段物理列<b>永不 DROP</b>，组件删除只置 lifecycle=RETIRED（方案 §6.3）
 *
 * @author 陈伟华
 */
@Service
public class FormTableManagerService {

    private static final Logger log = LoggerFactory.getLogger(FormTableManagerService.class);

    // ===================== 表名生成 =====================

    private static final String TABLE_PREFIX = "fe_frm_";

    /** 列前缀（避免和系统列冲突） */
    private static final String COLUMN_PREFIX = "f_";

    /** PG 表名最大 63 字符，留 9 给前缀+版本+hash */
    private static final int MAX_TABLE_NAME_LEN = 60;

    /** formKey 限长（DB 字段允许 64，但表名总长 60，安全起见限 30） */
    private static final int MAX_FORM_KEY_LEN = 30;

    /** 数据库列名限长 */
    private static final int MAX_COLUMN_LEN = 50;

    /** 系统保留字段（无需 f_ 前缀，物理表自带） */
    private static final Set<String> SYSTEM_COLUMNS = Set.of(
        "id", "inst_id", "proc_id", "proc_key", "step_id", "step_key", "task_id",
        "form_id", "form_key", "form_version", "starter", "dept_id",
        "data_status", "business_status",
        "create_by", "create_time", "update_by", "update_time", "submit_time",
        "del_flag", "tenant_id"
    );

    /** 允许的字段名正则 */
    private static final java.util.regex.Pattern FIELD_NAME_PATTERN = java.util.regex.Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,40}$");

    /** PG 保留字（基础集合，子集） */
    private static final Set<String> PG_RESERVED = Set.of(
        "user", "order", "group", "table", "select", "from", "where",
        "index", "view", "type", "key", "value", "column", "database",
        "schema", "primary", "foreign", "check", "unique", "default"
    );

    /** widgetType → dbType 映射（前端组件类型 → PG 数据类型） */
    private static final Map<String, String[]> WIDGET_TO_DB_TYPE = new LinkedHashMap<>();
    static {
        // 值 = [dbType, defaultLength, defaultDecimal]
        //
        // 20261013-重建：键全部取自前端真实控件注册表
        //   D:\dev\oa-web\src\views\FormCreate\form-create-src\config\rule\*.js 中的 `const name`
        //   （不是猜的，是逐个文件读出来的；form-create v4 用 element-plus 系命名，
        //     与 element-ui 系的 elInput/elDatePicker 完全不同）
        // 实测发现的历史错配（真实事故，不是推测）：
        //   - 旧表把 datePicker 写成 date      → 实际是 elTreeSelect 被漏配，落到兜底
        //   - 旧表把 colorPicker 写成 colorPicker 但漏了 colorPicker 自身的 props 语义
        //   - 旧表用 element-ui 系的 elInput/elDatePicker 键匹配 element-plus 控件，
        //     而 camelCase 兜底（el_tree_select → 无此键）也匹配不上 ⇒ 全部落VARCHAR(255)
        //   - 旧表把兜底设成 VARCHAR(255)：未知控件若是 JSON 数组/对象，
        //     255 字符直接截断，数据静默丢失。本表兜底改为 JSONB（见 DEFAULT_TYPE）

        // ===== 文本 =====
        WIDGET_TO_DB_TYPE.put("input",          new String[]{"VARCHAR", "255", "0"});
        WIDGET_TO_DB_TYPE.put("text",           new String[]{"VARCHAR", "255", "0"});
        WIDGET_TO_DB_TYPE.put("password",       new String[]{"VARCHAR", "255", "0"});
        WIDGET_TO_DB_TYPE.put("textarea",       new String[]{"TEXT", "0", "0"});

        // ===== 富文本（全都是长文本/HTML）=====
        WIDGET_TO_DB_TYPE.put("editor",         new String[]{"TEXT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("fcEditor",       new String[]{"TEXT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("ckeditor",       new String[]{"TEXT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("tiptap",         new String[]{"TEXT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("tyeditor",       new String[]{"TEXT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("umoEditor",      new String[]{"TEXT", "0", "0"});

        // ===== 数值 =====
        WIDGET_TO_DB_TYPE.put("number",         new String[]{"NUMERIC", "18", "4"});
        // ⚠ 真实控件名是 inputNumber，不是 number。旧表只有 number 键 ⇒ inputNumber 落兜底
        WIDGET_TO_DB_TYPE.put("inputNumber",    new String[]{"NUMERIC", "18", "4"});
        WIDGET_TO_DB_TYPE.put("integer",        new String[]{"BIGINT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("slider",         new String[]{"NUMERIC", "10", "2"});
        WIDGET_TO_DB_TYPE.put("rate",           new String[]{"SMALLINT", "0", "0"});
        WIDGET_TO_DB_TYPE.put("switch",         new String[]{"SMALLINT", "0", "0"});

        // ===== 日期时间 =====
        // ⚠ 真实控件名是 datePicker / timePicker / dateRange / timeRange，
        //   旧表写成 date / datetime ⇒ 全部落兜底
        WIDGET_TO_DB_TYPE.put("date",           new String[]{"DATE", "0", "0"});
        WIDGET_TO_DB_TYPE.put("datePicker",     new String[]{"TIMESTAMP", "0", "0"});
        WIDGET_TO_DB_TYPE.put("datetime",       new String[]{"TIMESTAMP", "0", "0"});
        WIDGET_TO_DB_TYPE.put("timePicker",     new String[]{"TIME", "0", "0"});
        // 区间选择器返回 [start, end] 二元数组 ⇒ 必须 JSONB，用 VARCHAR 会被截断
        WIDGET_TO_DB_TYPE.put("dateRange",      new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("timeRange",      new String[]{"JSONB", "0", "0"});

        // ===== 单选/多选/下拉 =====
        WIDGET_TO_DB_TYPE.put("select",         new String[]{"VARCHAR", "64", "0"});
        WIDGET_TO_DB_TYPE.put("radio",          new String[]{"VARCHAR", "64", "0"});

        // ===== 树/级联/穿梭（结构化，一律 JSONB）=====
        WIDGET_TO_DB_TYPE.put("checkbox",       new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("tree",           new String[]{"JSONB", "0", "0"});
        // ⚠ 真实控件名是 elTreeSelect / elTransfer，旧表无此键 ⇒ 落兜底截断
        WIDGET_TO_DB_TYPE.put("elTreeSelect",   new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("cascader",       new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("elTransfer",     new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("transfer",       new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("treeSelect",     new String[]{"JSONB", "0", "0"});

        // ===== 组织/人员（OA 扩展控件）=====
        WIDGET_TO_DB_TYPE.put("user",           new String[]{"VARCHAR", "64", "0"});
        WIDGET_TO_DB_TYPE.put("dept",           new String[]{"VARCHAR", "64", "0"});
        WIDGET_TO_DB_TYPE.put("users",          new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("depts",          new String[]{"JSONB", "0", "0"});

        // ===== 附件/图片/签名 =====
        WIDGET_TO_DB_TYPE.put("upload",         new String[]{"VARCHAR", "500", "0"});
        WIDGET_TO_DB_TYPE.put("uploadMultiple", new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("signature",      new String[]{"TEXT", "0", "0"});
        // ⚠ 真实控件名是 signaturePad
        WIDGET_TO_DB_TYPE.put("signaturePad",   new String[]{"TEXT", "0", "0"});

        // ===== 颜色 =====
        // ⚠ 真实控件名是 colorPicker（带 P），旧表写成 colorPicker 但同时漏配实际值
        WIDGET_TO_DB_TYPE.put("colorPicker",    new String[]{"VARCHAR", "16", "0"});
        WIDGET_TO_DB_TYPE.put("color",          new String[]{"VARCHAR", "16", "0"});

        // ===== 容器/子表单/表格（表单设计器内部结构件）=====
        // ⚠ 以下这些虽有 field，但本身不承载用户数据，应存JSONB 而不是 VARCHAR
        WIDGET_TO_DB_TYPE.put("group",          new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("subForm",        new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("table",          new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("fcTable",        new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("tableForm",      new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("component",      new String[]{"JSONB", "0", "0"});

        // ===== 布局件（无数据语义，仅占位）=====
        WIDGET_TO_DB_TYPE.put("div",            new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("fcRow",          new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("row",            new String[]{"JSONB", "0", "0"});
        WIDGET_TO_DB_TYPE.put("col",            new String[]{"JSONB", "0", "0"});

        // 兜底：未知控件一律 JSONB。
        // 🔴 关键决策：旧兜底是 VARCHAR(255)，遇到未知控件存 JSON 会被静默截断。
        //    JSONB 存不下就报错（可发现），VARCHAR(255) 存不下就截断（不可发现）。
        //    选「宁可失败也不静默丢数据」。
        WIDGET_TO_DB_TYPE.put("default",        new String[]{"JSONB", "0", "0"});
    }

    /**
     * widgetType 家族兜底规则（精确键未命中时按「包含」匹配）。
     *
     * <p>20261013-新增。存在的理由：element-plus / element-ui 两代控件命名体系并存，
     * 单靠枚举维护必然再次漏配（如 fe_rsv_* 那次）。规则能把新控件家族
     * 一次性覆盖掉，而不是每加一个控件就补一个键。</p>
     *
     * <p>🔴 匹配语义是「<b>包含</b>」而非前缀。三次真实失败逼出来的：</p>
     * <ul>
     *   <li>{@code someRichEditorPro} —— 家族名在<b>中间</b>，首尾都匹配不到</li>
     *   <li>{@code dateRangeX} —— 尾部还带版本后缀 X，Range 落在中间</li>
     *   <li>{@code monthDayPickerX} —— 同理，Picker 落在中间</li>
     * </ul>
     * 真实控件命名是「产品前缀 + 家族名 + 版本后缀」的组合式（elTreeSelect / imgUpload /
     * dateTimePicker 都是这个形状），只认首尾等于漏掉绝大多数真实控件。</p>
     *
     * <p>值同样为 [dbType, defaultLength, defaultDecimal]，语义与上方静态表一致。</p>
     */
    private static final Map<String, String[]> WIDGET_PREFIX_RULES = new LinkedHashMap<>();
    static {
        // ⚠️ 顺序无关：matchPrefixRule 用「最长 key 优先」。
        // 同长度冲突靠显式约束避免 —— 例如 Date(4) 与 Time(4) 同长，
        // 所以 DateTime 必须比 Date 长（8>4）才能在 dateTimePickerX 上赢。
        // 富文本家族
        WIDGET_PREFIX_RULES.put("editor",    new String[]{"TEXT", "0", "0"});
        WIDGET_PREFIX_RULES.put("Editor",    new String[]{"TEXT", "0", "0"});
        // 日期时间家族（DateTime 必须先于 Date/Time 登记，长度更长自然优先）
        WIDGET_PREFIX_RULES.put("DateTime",  new String[]{"TIMESTAMP", "0", "0"});
        WIDGET_PREFIX_RULES.put("dateTime",  new String[]{"TIMESTAMP", "0", "0"});
        WIDGET_PREFIX_RULES.put("datetime",  new String[]{"TIMESTAMP", "0", "0"});
        WIDGET_PREFIX_RULES.put("date",      new String[]{"DATE", "0", "0"});
        WIDGET_PREFIX_RULES.put("Date",      new String[]{"DATE", "0", "0"});
        WIDGET_PREFIX_RULES.put("time",      new String[]{"TIME", "0", "0"});
        WIDGET_PREFIX_RULES.put("Time",      new String[]{"TIME", "0", "0"});
        // *Picker 家族：monthDayPicker / weekPicker / quarterPicker …。
        // ⚠️ 必须靠「包含 date/month/day」判定细粒度，单靠 Picker 只能定 TIMESTAMP。
        // 这里只登记 Picker → TIMESTAMP（最保守），更细的 date 前缀规则在上面已覆盖
        // dateTimePickerX 这类；monthDayPicker 这类日期选择器落到 TIMESTAMP 也安全
        // （PG 能接受 '2026-10-13' 字面量转 TIMESTAMP，损失的是存储精度而非正确性）。
        WIDGET_PREFIX_RULES.put("Picker",    new String[]{"TIMESTAMP", "0", "0"});
        WIDGET_PREFIX_RULES.put("picker",    new String[]{"TIMESTAMP", "0", "0"});
        // *Range 家族：dateRangeX / timeRangeX / monthRangeX 全部返回 [start, end]
        // 二元数组 ⇒ 必须 JSONB。长度 5 > date(4)/time(4)，能赢过它们。
        // （这也是一次真实失败：dateRangeX 原本被 date 规则抢成 DATE，区间第二个值直接丢）
        WIDGET_PREFIX_RULES.put("Range",     new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("range",     new String[]{"JSONB", "0", "0"});
        // 数值家族
        WIDGET_PREFIX_RULES.put("number",    new String[]{"NUMERIC", "18", "4"});
        WIDGET_PREFIX_RULES.put("Number",    new String[]{"NUMERIC", "18", "4"});
        WIDGET_PREFIX_RULES.put("digit",     new String[]{"BIGINT", "0", "0"});
        // 结构化家族（树/级联/穿梭/多选，值必然是数组或对象）
        WIDGET_PREFIX_RULES.put("tree",      new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Tree",      new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("cascader",  new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Cascader",  new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("transfer",  new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Transfer",  new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("select",    new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Select",    new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("checkbox",   new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Checkbox",  new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("radio",     new String[]{"VARCHAR", "64", "0"});
        WIDGET_PREFIX_RULES.put("Radio",     new String[]{"VARCHAR", "64", "0"});
        // 附件家族
        WIDGET_PREFIX_RULES.put("upload",    new String[]{"VARCHAR", "500", "0"});
        WIDGET_PREFIX_RULES.put("Upload",    new String[]{"VARCHAR", "500", "0"});
        // 签名/手写
        WIDGET_PREFIX_RULES.put("signature", new String[]{"TEXT", "0", "0"});
        WIDGET_PREFIX_RULES.put("Signature", new String[]{"TEXT", "0", "0"});
        // 颜色
        WIDGET_PREFIX_RULES.put("color",     new String[]{"VARCHAR", "16", "0"});
        WIDGET_PREFIX_RULES.put("Color",     new String[]{"VARCHAR", "16", "0"});
        // colorPicker / colorGradientPicker（11 字符）必须登记，否则会被 Picker(6) 抢成
        // TIMESTAMP —— 又一次「后缀式命名 + 长度不足」的组合陷阱。
        WIDGET_PREFIX_RULES.put("colorPicker",   new String[]{"VARCHAR", "16", "0"});
        WIDGET_PREFIX_RULES.put("ColorPicker",   new String[]{"VARCHAR", "16", "0"});
        WIDGET_PREFIX_RULES.put("GradientPicker", new String[]{"VARCHAR", "16", "0"});
        // 表格/子表单/容器
        WIDGET_PREFIX_RULES.put("table",     new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Table",     new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("form",      new String[]{"JSONB", "0", "0"});
        WIDGET_PREFIX_RULES.put("Form",      new String[]{"JSONB", "0", "0"});
        // elXXX 兜底（element-plus / element-ui 两代统一）⇒ JSONB 保守存
        WIDGET_PREFIX_RULES.put("el",        new String[]{"JSONB", "0", "0"});
    }

    /**
     * 前缀规则排序权重：值越大越优先。
     *
     * <p>🔴 「包含」匹配的必然副作用：短key 会变成万能捕获。
     * {@code el}只有 2 个字符，任何含 "el" 的控件名都会命中它
     * （monthDayPickerX 不含 el，但 elementPlusEdit 含），
     * 于是 {@code editor}(6) / {@code table}(5) 这些真正的家族规则全部失效。</p>
     *
     * <p>解决：给每条规则一个权重，取<b>权重最高</b>的命中项，而不是取 key 最长的。
     * 语义明确的家族规则（editor/table/upload/date）给高权重，
     * {@code el} 这种纯兜底给 0 权重，只能在没有更精确规则时生效。</p>
     */
    private static final Map<String, Integer> RULE_WEIGHT = Map.ofEntries(
        // 精确语义家族：高权重
        Map.entry("editor", 100), Map.entry("Editor", 100),
        Map.entry("upload", 100), Map.entry("Upload", 100),
        Map.entry("signature", 100), Map.entry("Signature", 100),
        Map.entry("table", 90), Map.entry("Table", 90),
        Map.entry("checkbox", 90), Map.entry("Checkbox", 90),
        Map.entry("transfer", 90), Map.entry("Transfer", 90),
        Map.entry("cascader", 90), Map.entry("Cascader", 90),
        Map.entry("DateTime", 90), Map.entry("dateTime", 90), Map.entry("datetime", 90),
        Map.entry("GradientPicker", 90), Map.entry("colorPicker", 90), Map.entry("ColorPicker", 90),
        // 区间选择：必须是 JSONB，优先级高于 date/time 家族
        Map.entry("Range", 85), Map.entry("range", 85),
        Map.entry("Picker", 80), Map.entry("picker", 80),
        Map.entry("date", 70), Map.entry("Date", 70),
        Map.entry("time", 70), Map.entry("Time", 70),
        Map.entry("number", 70), Map.entry("Number", 70),
        Map.entry("digit", 70),
        Map.entry("select", 70), Map.entry("Select", 70),
        Map.entry("radio", 70), Map.entry("Radio", 70),
        Map.entry("tree", 70), Map.entry("Tree", 70),
        Map.entry("color", 70), Map.entry("Color", 70),
        Map.entry("form", 60), Map.entry("Form", 60),
        // 纯兜底：权重 0，只有在没有更精确规则时才生效
        Map.entry("el", 0)
    );

    // ===================== 注入 =====================

    private final JdbcTemplate jdbcTemplate;
    private final FrmPhysicalTableMapper physicalTableMapper;
    private final FrmFieldMetaMapper fieldMetaMapper;
    private final ObjectMapper objectMapper;

    /** 20261013-chenweihua: 所有动态表 DDL 的唯一出口（收口 + 审计） */
    private final JdbcTemplateDdlExecutor ddlExecutor;

    /** 20261013-chenweihua: 借连接加会话级锁用（不直接用 jdbcTemplate 借，避免与锁连接混淆） */
    private final javax.sql.DataSource dataSource;

    /** 表名缓存：formKey → (version → tableName) */
    private final Map<String, Map<Integer, String>> tableNameCache = new ConcurrentHashMap<>();

    /** 字段元数据缓存：tableName → 字段列表 */
    private final Map<String, List<FrmFieldMetaPO>> fieldMetaCache = new ConcurrentHashMap<>();

    /**
     * 表存在性缓存：tableName → Boolean（5 分钟过期）
     * 用于 ReportService 高频 checkTableExists 调用，避免每次都查 pg_tables
     */
    private final Map<String, Boolean> tableExistsCache = new ConcurrentHashMap<>();
    private volatile long tableExistsCacheExpireAt = 0L;
    private static final long TABLE_EXISTS_CACHE_TTL_MS = 5L * 60_000L;

    @Autowired
    public FormTableManagerService(
        JdbcTemplate jdbcTemplate,
        FrmPhysicalTableMapper physicalTableMapper,
        FrmFieldMetaMapper fieldMetaMapper,
        ObjectMapper objectMapper,
        JdbcTemplateDdlExecutor ddlExecutor,
        javax.sql.DataSource dataSource
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.physicalTableMapper = physicalTableMapper;
        this.fieldMetaMapper = fieldMetaMapper;
        this.objectMapper = objectMapper;
        this.ddlExecutor = ddlExecutor;
        this.dataSource = dataSource;
    }

    // ===================== 公共入口 =====================

    /**
     * 确保物理表存在（不存在则建）
     *
     * <p>关键设计（20261013 重写并发锁部分）：</p>
     * <ol>
     *   <li><b>会话级 advisory lock</b>：原实现 {@code acquireFormKeyLockInTx} 直接
     *       {@code return true}（空壳），类注释却写着用了 pg_advisory_xact_lock ——
     *       注释与实现不符。改用 {@code pg_advisory_lock}（会话级），
     *       因为 xact_lock 在事务提交瞬间就释放，而本类 DDL 在事务外执行，锁根本保护不到 DDL。</li>
     *   <li><b>独占一条连接</b>：会话级锁必须加锁/建表/解锁全在同一条物理连接上。
     *       JdbcTemplate 每次调用都从 HikariCP 借还连接，若锁与解锁落在不同连接，
     *       解锁会失败并造成锁泄漏。</li>
     *   <li><b>DDL 在事务外</b>（PG 的 DDL 不能回滚），故连接必须 setAutoCommit(true)，
     *       否则会退化成事务级锁，重现原 bug。</li>
     *   <li><b>@Transactional self-call 失效</b>：persistMetadata / persistFieldMetas 是同类内调用，
     *       Spring 代理失效，用 self 注入的代理对象调用。</li>
     *   <li>二次调用幂等（IF NOT EXISTS + ON CONFLICT）</li>
     * </ol>
     *
     * @param schema 表单 schema
     * @return 物理表名
     */
    public String ensurePhysicalTable(FormSchema schema) {
        return ensurePhysicalTable(schema, JdbcTemplateDdlExecutor.TRIGGER_DESIGNER_SAVE);
    }

    /**
     * 20261013-chenweihua: 带触发来源的建表入口（供审计区分 DESIGNER_SAVE / FORM_PUBLISH / MIGRATION）
     *
     * @param schema        表单 schema
     * @param triggerSource 触发来源，见 {@link JdbcTemplateDdlExecutor} TRIGGER_* 常量
     * @return 物理表名
     */
    public String ensurePhysicalTable(FormSchema schema, String triggerSource) {
        if (schema == null || schema.getFormKey() == null || schema.getFormVersion() == null) {
            throw new IllegalArgumentException("FormSchema 缺少 formKey/formVersion");
        }
        String formKey = sanitizeFormKey(schema.getFormKey());
        int version = schema.getFormVersion();
        String tableName = generateTableName(formKey, version);

        // 0. 串行化同名 formKey 的并发 DDL（会话级锁，全程独占一条连接）
        long lockKeyId = advisoryLockKey(formKey);
        try (java.sql.Connection lockConn = dataSource.getConnection()) {
            // 🔴 必须非事务：否则 pg_advisory_lock 在 commit 时立即释放，等于没加锁
            lockConn.setAutoCommit(true);
            if (!acquireFormKeyLock(lockConn, lockKeyId, LOCK_TIMEOUT_SECONDS)) {
                // 拿不到锁说明同 formKey 正有并发建表在跑。
                // 此时继续执行是危险的（可能建出两张表），
                // 但直接失败也不对（用户只是多点了两次保存）。
                // 折中：短暂等待后重查表是否已被并发线程建好，建好了就复用。
                log.warn("[FormTableManager] 获取 formKey 锁超时 formKey={}，检查是否已被并发线程创建", formKey);
                if (checkTableExists(tableName)) {
                    FrmPhysicalTablePO concurrent = physicalTableMapper.selectByFormKeyVersion(formKey, version);
                    if (concurrent != null) {
                        tableNameCache.computeIfAbsent(formKey, k -> new ConcurrentHashMap<>())
                            .put(version, tableName);
                        return tableName;
                    }
                }
                throw new IllegalStateException(
                    "并发建表超时（formKey=" + formKey + " version=" + version + "），请稍后重试");
            }

            try {
                return doEnsurePhysicalTable(schema, formKey, version, tableName, triggerSource);
            } finally {
                releaseFormKeyLock(lockConn, lockKeyId);
            }
        } catch (java.sql.SQLException sqle) {
            throw new IllegalStateException("获取数据库连接失败（建表 formKey=" + formKey + "）: " + sqle.getMessage(), sqle);
        }
    }

    /**
     * 20261013-chenweihua: 真正的建表编排（原 ensurePhysicalTable 主体）
     *
     * <p>拆出来是因为「持锁」与「建表」必须分离：前者管连接生命周期，后者管业务编排。
     * 合成一个方法会让 try-with-resources 的作用域覆盖到元数据事务，
     * 而元数据事务需要借<b>另一条</b>连接（REQUIRES_NEW），两者混在一起极易出错。</p>
     */
    private String doEnsurePhysicalTable(FormSchema schema, String formKey, int version,
                                         String tableName, String triggerSource) {
        // 1. 看元数据（不带事务，Mapper 自带事务）
        FrmPhysicalTablePO existing = physicalTableMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", formKey)
                .eq("form_version", version)
        );

        // 2. 看物理表是否真的存在（防止元数据脏）
        boolean tableExists = checkTableExists(tableName);

        if (existing != null && tableExists) {
            // 增量同步：新增字段 ADD COLUMN + 识别退役字段（DDL 在事务外）
            syncAddColumnsIfNeeded(existing, schema);
            syncFieldLifecycles(existing, schema);
            tableNameCache.computeIfAbsent(formKey, k -> new ConcurrentHashMap<>()).put(version, tableName);
            return tableName;
        }

        // 20260724-修复：元数据缺失但物理表已存在（之前 JSONB 报错导致元数据没写进去，
        //              但 DDL 已 CREATE TABLE 成功的情况），直接补元数据 + 字段元数据，不重建
        if (existing == null && tableExists) {
            log.warn("[FormTableManager] 元数据缺失但物理表已存在，补写元数据 formKey={}, version={}, table={}",
                formKey, version, tableName);
            FrmPhysicalTablePO po = self().persistMetadata(schema, formKey, version, tableName);
            if (po == null) {
                throw new IllegalStateException("补写元数据失败 formKey=" + formKey + " version=" + version);
            }
            // 字段元数据用 INSERT ... ON CONFLICT DO NOTHING 兜底
            if (schema.getFields() != null && !schema.getFields().isEmpty()) {
                self().persistFieldMetas(po.getId(), schema.getFields());
            }
            tableNameCache.computeIfAbsent(formKey, k -> new ConcurrentHashMap<>()).put(version, tableName);
            fieldMetaCache.remove(tableName);
            return tableName;
        }

        // 3. 建物理表（DDL 在事务外，PG DDL 不可回滚）
        String createSql = generateCreateTableSql(tableName, schema);
        executeDdl("CREATE_TABLE", formKey, version, tableName, createSql, schema.getFormName(), triggerSource);

        // 4. 写元数据（事务内，失败可回滚）
        //    ⚠ 关键：self-injection 拿代理对象，否则 @Transactional 失效
        FrmPhysicalTablePO po = self().persistMetadata(schema, formKey, version, tableName);
        if (po == null) {
            // 元数据写入彻底失败——必须报错，否则后续 getTableName/form data 都会失败
            String errMsg = String.format(
                "物理表 DDL 成功（table=%s），但元数据写入失败 formKey=%s, version=%d。请检查 fe_frm_physical_table 是否存在",
                tableName, formKey, version);
            log.error("[FormTableManager] {}", errMsg);
            throw new IllegalStateException(errMsg);
        }
        // 5. 写字段元数据（失败也抛，因为后续 getFieldMetas 会失败）
        if (schema.getFields() != null && !schema.getFields().isEmpty()) {
            self().persistFieldMetas(po.getId(), schema.getFields());
        }

        // 6. 刷新缓存
        tableNameCache.computeIfAbsent(formKey, k -> new ConcurrentHashMap<>()).put(version, tableName);
        fieldMetaCache.remove(tableName);

        log.info("[FormTableManager] 物理表已创建 formKey={}, version={}, table={}, fields={}",
            formKey, version, tableName, schema.getFields() == null ? 0 : schema.getFields().size());
        return tableName;
    }

    /**
     * self 注入（拿代理对象，使 @Transactional 在 self-call 时生效）
     * 注意：通过 ApplicationContext 拿当前 bean 的代理对象
     */
    private volatile FormTableManagerService selfProxy;
    @Autowired
    @org.springframework.context.annotation.Lazy
    private org.springframework.context.ApplicationContext applicationContext;

    private FormTableManagerService self() {
        if (selfProxy == null) {
            synchronized (this) {
                if (selfProxy == null) {
                    try {
                        selfProxy = applicationContext.getBean(FormTableManagerService.class);
                    } catch (Exception e) {
                        log.warn("[FormTableManager] self 注入失败，退化使用 this: {}", e.getMessage());
                        selfProxy = this;
                    }
                }
            }
        }
        return selfProxy;
    }

    /** 会话级锁的等待上限（秒）。超时由上层决定放弃还是重查。 */
    private static final int LOCK_TIMEOUT_SECONDS = 10;

    /**
     * 20261013-chenweihua: {@link #generateCreateTableSql} 的 static 包装（供单测）
     *
     * <p>建表 SQL 生成是纯函数（无 DB 交互），但原方法是实例方法（历史原因）。
     * 单测要验证「建表模板含哪些列」「有没有 DROP COLUMN」这些不变量，
     * 为此构造一个带 4 个 mock 依赖的 Spring Bean 纯属浪费。
     * 加 static 包装后单测零依赖，也顺带明确了「这个方法不该碰 DB」这一事实。</p>
     */
    static String generateCreateTableSqlStatic(String tableName, FormSchema schema) {
        return new FormTableManagerService(null, null, null, null, null, null)
            .generateCreateTableSql(tableName, schema);
    }

    /** 20261013-chenweihua: {@link #generateAddColumnSql} 的 static 包装（供单测） */
    static String generateAddColumnSqlStatic(String tableName, FormSchema.FieldSchema f) {
        return new FormTableManagerService(null, null, null, null, null, null)
            .generateAddColumnSql(tableName, f);
    }

    /** 20261013-chenweihua: {@link #generateIndexSqls} 的 static 包装（供单测） */
    static List<String> generateIndexSqlsStatic(String tableName) {
        return new FormTableManagerService(null, null, null, null, null, null)
            .generateIndexSqls(tableName);
    }

    /** 单次轮询锁的间隔（毫秒）。太小会空转烧 CPU，太大影响响应。 */
    private static final long LOCK_POLL_INTERVAL_MS = 50L;

    /**
     * 20261013-chenweihua: 会话级 advisory lock（原实现是空壳，见方法体说明）
     *
     * <p>🔴 为什么不能用 pg_advisory_xact_lock：本类的 DDL 在<b>事务外</b>执行
     * （PG 的 DDL 不能回滚），事务提交瞬间 xact_lock 就释放了，
     * 并发保存同一表单会同时进入建表流程 ⇒ 建出两张表或报 duplicate table。
     * 原实现直接 {@code return true}，类注释却写着用了 advisory lock —— 注释与实现不符。</p>
     *
     * <p>为什么必须独占连接：pg_advisory_lock 是<b>会话级</b>，
     * 而 JdbcTemplate 每次 query 都从 HikariCP 借还连接，
     * 加锁和解锁若落在不同连接上 ⇒ 解锁失败 + 锁泄漏。
     * 所以本方法接收一条由调用方 try-with-resources 持有的连接，
     * 并要求调用方先 setAutoCommit(true)（否则退化成 xact_lock，重现原 bug）。</p>
     *
     * <p>用 try 锁 + 轮询而非阻塞锁：阻塞锁会让请求线程无限期挂住，
     * 而建表是低频操作，等待几秒仍拿不到就说明有别的问题（如死锁残留），
     * 此时快速失败并让上层给出可读错误，比让用户干等更好。</p>
     *
     * @param conn           已 setAutoCommit(true) 的独占连接
     * @param lockKeyId      锁键（见 {@link #advisoryLockKey}）
     * @param timeoutSeconds 等待上限
     * @return true=拿到锁；false=超时未拿到（并发中）
     */
    private boolean acquireFormKeyLock(java.sql.Connection conn, long lockKeyId, int timeoutSeconds) {
        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (true) {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(
                "SELECT pg_try_advisory_lock(?)")) {
                ps.setLong(1, lockKeyId);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getBoolean(1)) {
                        return true;
                    }
                }
            } catch (java.sql.SQLException e) {
                // 拿不到锁与数据库异常要区分：前者是并发，后者是故障，直接抛
                throw new IllegalStateException("获取 formKey advisory lock 失败: " + e.getMessage(), e);
            }
            if (System.currentTimeMillis() >= deadline) {
                return false;
            }
            try {
                Thread.sleep(LOCK_POLL_INTERVAL_MS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }

    /**
     * 20261013-chenweihua: 释放会话级 advisory lock
     *
     * <p>必须在与加锁<b>相同</b>的连接上调用，否则解锁失败（返回 false）
     * 且该锁会一直持有到那条连接的会话结束 —— 表现为「之后所有该 formKey 的保存都卡 10 秒超时」。</p>
     */
    private void releaseFormKeyLock(java.sql.Connection conn, long lockKeyId) {
        try (java.sql.PreparedStatement ps = conn.prepareStatement(
            "SELECT pg_advisory_unlock(?)")) {
            ps.setLong(1, lockKeyId);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next() && !rs.getBoolean(1)) {
                    // 解锁失败说明当前连接并未持有该锁 —— 属于异常状态，必须让人知道
                    log.error("[FormTableManager] advisory lock 解锁失败 lockKeyId={}（该连接可能不是加锁时那条）", lockKeyId);
                }
            }
        } catch (java.sql.SQLException e) {
            log.error("[FormTableManager] advisory lock 解锁异常 lockKeyId={}: {}", lockKeyId, e.getMessage());
        }
    }

    /**
     * 20261013-chenweihua: formKey → advisory lock 键
     *
     * <p>🔴 必须显式 ::bigint：{@code hashtext()} 返回 int4，
     * 而 {@code pg_advisory_lock(bigint)} 只有一个单参重载，
     * 传 int4 会命中 {@code pg_advisory_lock(int4, int4)} 的两参重载从而编译/运行失败。
     * 清单任务卡在这一点上写的是「hashtext(formKey)::bigint」，此处落实为参数化绑定。</p>
     *
     * <p>加一个固定盐值前缀，避免 hashtext 的输出与别的业务模块的 advisory lock 撞键
     * （PG 的 advisory lock 是<b>全库</b>命名空间，不分模块）。</p>
     */
    static long advisoryLockKey(String formKey) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(("fe_frm_ddl:" + formKey).getBytes(StandardCharsets.UTF_8));
            long h = java.nio.ByteBuffer.wrap(digest).getLong();
            // 保留 63 位：PG bigint 是有符号 64 位，最高位必须清掉，否则 hashtext 溢出成负数区间
            return h & Long.MAX_VALUE;
        } catch (Exception e) {
            // 理论不可达（MD5 在所有 JRE 都有）。真到了这一步，宁可用 formKey 的稳定 hash 也不能不加锁
            log.error("[FormTableManager] MD5 不可用，退化为 formKey.hashCode() 作为锁键: {}", e.getMessage());
            return ("fe_frm_ddl:" + formKey).hashCode() & Long.MAX_VALUE;
        }
    }

    /**
     * 写物理表元数据（事务内）
     */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public FrmPhysicalTablePO persistMetadata(FormSchema schema, String formKey, int version, String tableName) {
        try {
            // 用 PG INSERT ... ON CONFLICT 兜底并发（竞态 T1/T2 同时 select 都没看到 → 同时 insert）
            // ON CONFLICT (form_key, form_version) DO NOTHING 保证幂等
            FrmPhysicalTablePO po = new FrmPhysicalTablePO();
            po.setFormKey(formKey);
            po.setFormVersion(version);
            po.setTableName(tableName);
            po.setTableComment(schema.getFormName());
            po.setSchemaJson(serializeSchemaFields(schema));
            po.setProcKeys(new ArrayList<>());
            po.setStatus((short) 1);
            po.setActivated((short) 1);
            po.setRecordCount(0L);
            po.setCreatedBy("system");
            po.setCreatedTime(LocalDateTime.now());
            po.setUpdatedTime(LocalDateTime.now());
            int affected = physicalTableMapper.insertWithJsonb(po);
            // affected = 1：插入成功；affected = 0：ON CONFLICT (form_key, form_version) DO NOTHING 命中
            // 20260724-改：直接走手写 XML（带 ::jsonb cast），不再依赖 MP 自动 SQL，
            //             同时 ON CONFLICT 兜底并发场景，避免 DuplicateKeyException
            if (affected > 0) {
                return po;
            }
            // 兜底：ON CONFLICT DO NOTHING 命中，重新查询
            FrmPhysicalTablePO existed = physicalTableMapper.selectByFormKeyVersion(formKey, version);
            if (existed == null) {
                throw new IllegalStateException("ON CONFLICT 命中但查不到记录，formKey=" + formKey + " version=" + version);
            }
            return existed;
        } catch (org.springframework.dao.DuplicateKeyException dupEx) {
            // UNIQUE 约束冲突（并发场景）→ 重新查询
            log.warn("[FormTableManager] 物理表元数据 UNIQUE 冲突（并发场景），重新查询 formKey={}, version={}",
                formKey, version);
            FrmPhysicalTablePO existed = physicalTableMapper.selectByFormKeyVersion(formKey, version);
            if (existed == null) {
                throw new IllegalStateException("UNIQUE 冲突但查不到记录，formKey=" + formKey + " version=" + version);
            }
            return existed;
        } catch (Exception e) {
            log.error("[FormTableManager] 写 fe_frm_physical_table 失败 formKey={}, version={}", formKey, version, e);
            throw new RuntimeException("物理表元数据写入失败: " + e.getMessage(), e);
        }
    }

    /**
     * 写字段元数据（事务内）
     *
     * 性能优化：
     *   - 先 SELECT 出该 table_id 下所有 db_column
     *   - 只 INSERT 新出现的字段（不在 existingCols 中的）
     *   - N 字段 → 1 次 SELECT + 1-N 次 INSERT（每个新字段）
     *   - 比逐字段 SELECT count(*) + INSERT 快一个量级
     */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void persistFieldMetas(Long tableId, List<FormSchema.FieldSchema> fields) {
        if (fields == null || fields.isEmpty()) return;
        try {
            // 1. 一次 SELECT 拿所有已存在的 db_column
            List<FrmFieldMetaPO> existing = fieldMetaMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmFieldMetaPO>()
                    .eq("table_id", tableId)
            );
            Set<String> existingCols = existing.stream()
                .map(FrmFieldMetaPO::getDbColumn)
                .collect(Collectors.toSet());

            // 2. 计算下一个 ordinal（在已有最大值上加）
            int maxOrdinal = existing.stream()
                .mapToInt(f -> f.getOrdinal() == null ? 0 : f.getOrdinal())
                .max().orElse(0);

            // 3. 批量 INSERT 只插入新字段（捕获 DuplicateKey 兜底并发）
            int nextOrdinal = maxOrdinal;
            int inserted = 0;
            int skipped = 0;
            for (FormSchema.FieldSchema f : fields) {
                String dbCol = COLUMN_PREFIX + f.getFieldName();
                if (existingCols.contains(dbCol)) {
                    skipped++;
                    continue;
                }
                nextOrdinal++;
                FrmFieldMetaPO fm = new FrmFieldMetaPO();
                fm.setTableId(tableId);
                fm.setFieldName(f.getFieldName());
                fm.setDbColumn(dbCol);
                fm.setDbType(f.getDbType());
                fm.setDbLength(f.getDbLength());
                fm.setDbDecimal(f.getDbDecimal());
                fm.setNullable(f.getNullable() != null && f.getNullable() == 1 ? (short) 1 : (short) 0);
                fm.setDbComment(f.getTitle());
                fm.setDefaultValue(f.getDefaultValue());
                fm.setOrdinal(nextOrdinal);
                fm.setWidgetType(f.getWidgetType());
                // 20261013-chenweihua（B1/F1.2）：新插入的字段一律 ACTIVE
                fm.setLifecycle(FieldLifecycle.ACTIVE.name());
                fm.setCreatedTime(LocalDateTime.now());
                try {
                    fieldMetaMapper.insert(fm);
                    inserted++;
                } catch (org.springframework.dao.DuplicateKeyException dupEx) {
                    // 并发场景：另一线程已插入同 (table_id, db_column)
                    // 不视为错误，记日志
                    log.debug("[FormTableManager] 字段元数据已存在（并发）tableId={}, col={}",
                        tableId, dbCol);
                    skipped++;
                }
            }
            log.debug("[FormTableManager] persistFieldMetas 完成 tableId={}, total={}, inserted={}, skipped={}",
                tableId, fields.size(), inserted, skipped);
        } catch (Exception e) {
            log.error("[FormTableManager] 写 fe_frm_field_meta 失败 tableId={}", tableId, e);
            throw new RuntimeException("字段元数据写入失败: " + e.getMessage(), e);
        }
    }

    /**
     * 通过 formKey + version 拿到物理表名（保证返回）
     */
    public String getTableName(String formKey, int version) {
        formKey = sanitizeFormKey(formKey);
        Map<Integer, String> versionMap = tableNameCache.get(formKey);
        if (versionMap != null) {
            String t = versionMap.get(version);
            if (t != null) return t;
        }
        FrmPhysicalTablePO po = physicalTableMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", formKey)
                .eq("form_version", version)
        );
        if (po == null) return null;
        tableNameCache.computeIfAbsent(formKey, k -> new ConcurrentHashMap<>()).put(version, po.getTableName());
        return po.getTableName();
    }

    /**
     * 取字段元数据（用于前端展示）
     */
    public List<FrmFieldMetaPO> getFieldMetas(String tableName) {
        List<FrmFieldMetaPO> cached = fieldMetaCache.get(tableName);
        if (cached != null) return cached;
        FrmPhysicalTablePO po = physicalTableMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmPhysicalTablePO>()
                .eq("table_name", tableName)
        );
        if (po == null) return Collections.emptyList();
        List<FrmFieldMetaPO> fields = fieldMetaMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmFieldMetaPO>()
                .eq("table_id", po.getId())
                .orderByAsc("ordinal")
        );
        fieldMetaCache.put(tableName, fields);
        return fields;
    }

    /**
     * 启动时刷新缓存（Spring 容器启动后调用）
     */
    public void refreshCache() {
        log.info("[FormTableManager] 刷新缓存...");
        invalidateTableExistsCacheAll();
        List<FrmPhysicalTablePO> all = physicalTableMapper.selectList(null);
        for (FrmPhysicalTablePO po : all) {
            tableNameCache.computeIfAbsent(po.getFormKey(), k -> new ConcurrentHashMap<>())
                .put(po.getFormVersion(), po.getTableName());
            fieldMetaCache.remove(po.getTableName());
        }
        log.info("[FormTableManager] 缓存刷新完成: {} 张表", all.size());
    }

    /**
     * 列出所有物理表（用于管理员界面）
     */
    public List<FrmPhysicalTablePO> listAllPhysicalTables() {
        return physicalTableMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmPhysicalTablePO>()
                .orderByDesc("created_time")
        );
    }

    // ===================== DDL 生成 =====================

    /**
     * 生成 CREATE TABLE SQL（不含 COMMENT；COMMENT ON TABLE 在 executeDdl 里发）
     * 同时给关键列加 INDEX（避免大表全表扫）
     */
    String generateCreateTableSql(String tableName, FormSchema schema) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE IF NOT EXISTS ").append(quoteIdent(tableName)).append(" (\n");

        // 系统列
        //
        // 20261013-chenweihua（F9.2）：id 由 BIGSERIAL 改为 BIGINT，不用序列。
        //   理由：序列在多实例部署下产生争用，且与 PO 的 IdType.ASSIGN_ID 语义不一致
        //   （V20261013_02__frm_table_sync_status.sql 注释里已记录过这个历史教训）。
        //   PRIMARY KEY 用表级约束写在括号末尾，与下面的 UNIQUE 约束并列。
        //   ⚠️🔴 跨文件硬依赖，不可单独上线：动态表的写入方是
        //   FormDataRepository.upsertByInstIdAndStepId，它走裸 JdbcTemplate
        //   「INSERT ... ON CONFLICT」，列清单由白名单拼出，**不会带 id**。
        //   ⇒ 新表 id 无默认值 ⇒ 不补 id 就插入失败。
        //   必须与 B4/F4.5（写入方改为显式赋雪花 id）一起发布。
        sb.append("    id              BIGINT       NOT NULL,\n");
        sb.append("    inst_id         VARCHAR(64)  NOT NULL,\n");
        sb.append("    proc_id         VARCHAR(64),\n");
        sb.append("    proc_key        VARCHAR(64),\n");
        sb.append("    step_id         VARCHAR(64),\n");
        sb.append("    step_key        VARCHAR(64),\n");
        sb.append("    task_id         VARCHAR(64),\n");
        sb.append("    form_id         VARCHAR(64),\n");
        sb.append("    form_key        VARCHAR(64)  NOT NULL,\n");
        sb.append("    form_version    INT          NOT NULL,\n");
        sb.append("    starter         VARCHAR(64),\n");
        sb.append("    dept_id         VARCHAR(64),\n");
        sb.append("    data_status     VARCHAR(16)  DEFAULT 'submitted',\n");
        sb.append("    business_status VARCHAR(16),\n");

        // 业务字段
        if (schema.getFields() != null) {
            for (FormSchema.FieldSchema f : schema.getFields()) {
                sb.append("    ").append(buildColumnDdl(f)).append(",\n");
            }
        }

        // 20261013-chenweihua: 业务主键 + JSONB 兜底列（方案 §10.1、§6.4）
        //   biz_key —— 业务主键，让数据可脱离流程实例独立存在。
        //              流程场景 = {instId}:{stepId}；独立场景 = standalone:{uuid}
        //   f_ext   —— 兜底列，DDL 失败时数据先进这里，补偿成功后提升为真实列。
        //              保留它不是为了兼容，是为了健壮性（每行约多 40 字节）。
        //
        // ⚠️ f_ext 以 f_ 开头，会被「业务列 = left(column_name,2)='f_'」的统计口径计入。
        //   这是刻意的：它确实由本引擎写入，且 B9 的统计要能看见它。
        //   但也意味着 f_ext 的存在会让「业务列数」比设计器里的字段数多 1 ——
        //   任何对账逻辑都必须显式排除 f_ext，不能靠列名前缀区分。
        sb.append("    biz_key         VARCHAR(128),\n");
        sb.append("    f_ext           JSONB,\n");

        // 审计列
        sb.append("    create_by       VARCHAR(64),\n");
        sb.append("    create_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,\n");
        sb.append("    update_by       VARCHAR(64),\n");
        sb.append("    update_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,\n");
        sb.append("    submit_time     TIMESTAMP,\n");
        sb.append("    del_flag        SMALLINT     NOT NULL DEFAULT 0,\n");
        // 20261013-变更：tenant_id 由 BIGINT DEFAULT 0 改为 VARCHAR(20) DEFAULT '000000'。
        // 与全库 700+ 表（含 fe_frm_physical_table 等元数据表）对齐。
        // 原类型不一致没暴露，是因为动态表读写全走 JdbcTemplate 绕开了 MP 租户拦截器链；
        // 一旦动态表进入 MP 视野，拦截器注入的 StringValue('000000') 会让 PG 报
        // invalid input syntax for type bigint。存量表已由
        // V20261013__frm_tenant_id_varchar.sql 迁移（36 行数据 0 值归一为 '000000'）。
        sb.append("    tenant_id       VARCHAR(20)  NOT NULL DEFAULT '000000',\n");
        // 20261013-chenweihua（F9.2）：主键约束从内联 BIGSERIAL PRIMARY KEY 移到这里，
        //   这样 id 列本身可以不带序列默认值。
        sb.append("    CONSTRAINT ").append(quoteIdent(generatePrimaryKeyName(tableName))).append(" PRIMARY KEY (id),\n");
        sb.append("    CONSTRAINT ").append(quoteIdent(generateUniqueConstraintName(tableName))).append(" UNIQUE (inst_id, step_id)\n");
        sb.append(")");
        return sb.toString();
    }

    /**
     * 生成 CREATE INDEX SQL
     *
     * <p>20261013-chenweihua（F9.1）索引策略收敛：7 个 → 2 个。</p>
     *
     * <p><b>收敛依据（硬规则，不是维护中的清单）</b>：
     * 本表所有<b>业务列一律以 {@code f_} 开头</b>（见 COLUMN_PREFIX），
     * 系统列一律不带该前缀。因此「带 f_ 前缀的列」= 业务列，无需维护系统列黑名单 ——
     * 黑名单会追不上运行期新增的系统列（B0 加 tenant_id 时就险些漏掉）。</p>
     *
     * <p>保留的两个索引及其理由：</p>
     * <ol>
     *   <li>{@code (form_id, form_version)}：报表/数据管理页按表单版本聚合，
     *       是唯一的高基数组合条件，删掉必然全表扫。</li>
     *   <li>{@code (create_time DESC)}：列表页默认按时间倒序，
     *       且带 {@code WHERE del_flag=0} 部分索引条件 ——
     *       绝大多数查询都带这个条件，让索引只覆盖未删除数据，体积与命中都更优。</li>
     * </ol>
     *
     * <p>删掉的 5 个单列索引（del_flag / tenant_id / data_status / step_key / starter）
     * 都是<b>低基数</b>列：PG 的 B-tree 在选择性低于约 1% 时，
     * 规划器基本不会用它，退化成全表扫还要额外付出索引维护成本。
     * del_flag 尤其糟糕 —— 只有 0/1 两个值，建它的唯一效果是拖慢每次 INSERT。</p>
     */
    List<String> generateIndexSqls(String tableName) {
        List<String> sqls = new ArrayList<>();
        String shortSuffix = shortHash(tableName);
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_form")
            + " ON " + quoteIdent(tableName) + " (form_id, form_version)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_create_time")
            + " ON " + quoteIdent(tableName) + " (create_time DESC) WHERE del_flag = 0");
        // 20261014-chenweihua（A5 实测暴露的缺口）：biz_key 部分唯一索引。
        // 之前只建在存量 6 张表上（来源不明，代码里查无此串），新建表完全没有它 ⇒
        // FormDataRepository.upsertByBizKey 的 ON CONFLICT (form_key, biz_key) 推断不到唯一索引，
        // PG 报 42P10 ⇒ 新建表单的「非流程场景写入」100% 失败。
        // WHERE del_flag = 0 是刻意保留的：软删（del_flag=1）的行不参与唯一约束，
        // 于是同一个 bizKey 在删除后可以重新插入，不会与历史已删行撞车。
        sqls.add("CREATE UNIQUE INDEX IF NOT EXISTS " + quoteIdent(generateBizUniqueIndexName(tableName))
            + " ON " + quoteIdent(tableName) + " (form_key, biz_key) WHERE del_flag = 0");
        return sqls;
    }

    /**
     * 20261014-chenweihua: 生成 biz_key 部分唯一索引名（与 upsertByBizKey 的冲突目标配套）
     *
     * <p>命名规则刻意与存量 6 张表上已有的索引保持一致：{@code uk_frm_biz_} + 表名去掉
     * {@code fe_frm_} 前缀，例如 {@code fe_frm_fd_6_v1 → uk_frm_biz_fd_6_v1}。
     * <b>不用 {@link #shortHash} 那种短哈希</b>，正因为存量表已按这个规则建过：
     * 换一套命名会让存量表上多出一个列组合完全相同的冗余索引
     * （{@code IF NOT EXISTS} 只按索引名判重，不会识别出"列一样"）。
     * 只有超过 PG 的 63 字符标识符上限时才退化为截断 + 短哈希。</p>
     */
    static String generateBizUniqueIndexName(String tableName) {
        String t = tableName.toLowerCase();
        if (t.startsWith(TABLE_PREFIX)) {
            t = t.substring(TABLE_PREFIX.length());
        }
        t = t.replaceAll("[^a-z0-9_]", "");
        String name = "uk_frm_biz_" + t;
        if (name.length() > 63) {
            name = "uk_frm_biz_" + t.substring(0, 20) + "_" + shortHash(tableName);
        }
        return name;
    }

    /**
     * 生成全局唯一的 UNIQUE 约束名（避免重名冲突）
     *
     * 问题：simpleTableNameSuffix 截断后短名可能碰撞，导致 PG 建约束时报 "constraint already exists"。
     * 修复：使用 shortHash(tableName)（4 字符），保证唯一性。
     *
     * 20260724-变更：从 uk_frm_<hash>_inst 改成 uk_frm_<hash>_inst_step
     *   - 原约束 UNIQUE(inst_id) 不支持"同一表单在不同步骤独立保存"
     *   - 新约束 UNIQUE(inst_id, step_id) 支持：
     *       a) 共享：所有共享步骤的 step_id 都填"源步骤" → 同一行
     *       b) 独立：每个步骤自己的 step_id → 多行
     */
    static String generateUniqueConstraintName(String tableName) {
        return "uk_frm_" + shortHash(tableName) + "_inst_step";
    }

    /**
     * 20261013-chenweihua: 生成主键约束名（F9.2 把主键从内联语法改为表级约束时需要）
     *
     * <p>必须显式命名：PG 对未命名约束会自动生成 {@code <table>_pkey}，
     * 那样所有动态表的主键约束名就成了 {@code fe_frm_fd_6_v1_pkey} 这种带表名的形式，
     * 跨表 DDL 脚本（归档、迁移）无法用统一模式匹配。</p>
     */
    static String generatePrimaryKeyName(String tableName) {
        return "pk_frm_" + shortHash(tableName);
    }

    /**
     * 生成单列 DDL（含 COMMENT）
     *
     * 防御性校验：
     *   - dbLength 限 [1, 8192]（超出截断/上提，避免 SQL 报错）
     *   - dbDecimal 限 [0, dbLength]
     *   - 默认值按 dbType 选择引号 / 不加引号（数字 / 布尔 / null 不引）
     */
    private String buildColumnDdl(FormSchema.FieldSchema f) {
        String colName = quoteIdent(COLUMN_PREFIX + sanitizeFieldName(f.getFieldName()));
        String dbType = f.getDbType();
        StringBuilder sql = new StringBuilder();
        sql.append(colName).append(" ");

        int len = f.getDbLength() == null ? -1 : f.getDbLength();
        int dec = f.getDbDecimal() == null ? 0 : f.getDbDecimal();

        switch (dbType) {
            case "VARCHAR":
                int vlen = clampRange(len, 1, 8192, 255);
                sql.append("VARCHAR(").append(vlen).append(")");
                break;
            case "TEXT":
                sql.append("TEXT");
                break;
            case "BIGINT":
                sql.append("BIGINT");
                break;
            case "NUMERIC":
                int nlen = clampRange(len, 1, 1000, 18);
                int ndec = clampRange(dec, 0, nlen, 4);
                sql.append("NUMERIC(").append(nlen).append(",").append(ndec).append(")");
                break;
            case "DATE":
                sql.append("DATE");
                break;
            case "TIMESTAMP":
                sql.append("TIMESTAMP");
                break;
            case "JSONB":
                sql.append("JSONB");
                break;
            case "SMALLINT":
                sql.append("SMALLINT");
                break;
            default:
                sql.append("VARCHAR(255)");
        }

        if (f.getNullable() != null && f.getNullable() == 0) {
            sql.append(" NOT NULL");
        } else {
            sql.append(" DEFAULT NULL");
        }
        // 默认值：按类型选择字面量
        if (f.getDefaultValue() != null && !f.getDefaultValue().isEmpty()) {
            sql.append(" DEFAULT ").append(buildDefaultLiteral(f.getDefaultValue(), dbType));
        }
        return sql.toString();
    }

    /** 把 val 夹在 [min, max]，非法时用 fallback */
    private int clampRange(Integer val, int min, int max, int fallback) {
        if (val == null) return fallback;
        if (val < min) return min;
        if (val > max) return max;
        return val;
    }

    /**
     * 默认值字面量
     *   - VARCHAR/TEXT/JSONB/CHAR：用单引号包裹 + 转义单引号
     *   - 数字类型：toString 后不加引号
     *   - 布尔：true/false（PG 没有 BOOLEAN，统一 SMALLINT 0/1）
     *   - 其它：toString 加引号
     *
     * 注：dbComment 等 COMMENT ON TABLE 用 escapeSqlString()。
     */
    private String buildDefaultLiteral(String val, String dbType) {
        switch (dbType) {
            case "BIGINT":
            case "NUMERIC":
                try { return new java.math.BigDecimal(val).toPlainString(); }
                catch (Exception e) { return stringLiteral(val); }
            case "SMALLINT":
                if (val.equalsIgnoreCase("true")) return "1";
                if (val.equalsIgnoreCase("false")) return "0";
                try { return Short.toString(Short.parseShort(val)); }
                catch (Exception e) { return "0"; }
            default:
                // 20261018-chenweihua-安全整改（L-2）：统一走 stringLiteral，
                // 由它把「服务端 standard_conforming_strings 必须为 on」这个隐式
                // 前提换成显式的反斜杠拒绝。VARCHAR/TEXT/JSONB/DATE/TIMESTAMP
                // 以及未知类型都落到这里，语义与原先逐分支翻倍完全一致。
                return stringLiteral(val);
        }
    }

    /**
     * 生成 ADD COLUMN SQL
     */
    String generateAddColumnSql(String tableName, FormSchema.FieldSchema f) {
        String colName = COLUMN_PREFIX + sanitizeFieldName(f.getFieldName());
        StringBuilder sql = new StringBuilder();
        sql.append("ALTER TABLE ").append(quoteIdent(tableName))
           .append(" ADD COLUMN IF NOT EXISTS ")
           .append(buildColumnDdl(f));
        return sql.toString();
    }

    /**
     * 执行 DDL（带审计）
     *
     * 关键设计：
     *   - 主 DDL（CREATE/ADD/DROP）成功才记 success=1，失败记 success=0
     *   - COMMENT ON TABLE 和 CREATE INDEX 是"装饰性"操作，
     *     失败不影响主 DDL 已成功的状态，仅记 WARN
     *   - 这样能区分"建表失败"和"建表成功但注释失败"，不误导运维
     */
    void executeDdl(String ddlType, String formKey, Integer version, String tableName, String ddlSql, String tableComment) {
        executeDdl(ddlType, formKey, version, tableName, ddlSql, tableComment,
            JdbcTemplateDdlExecutor.TRIGGER_DESIGNER_SAVE);
    }

    /**
     * 20261013-chenweihua: 执行 DDL（带审计 + 触发来源）
     *
     * <p>🔴 所有 DDL 一律经 {@link JdbcTemplateDdlExecutor#execute} 出口，
     * 不再直接调 jdbcTemplate.execute —— 这是 F6.4「DDL 执行器收口」的目的：
     * 审计与加锁只在一处实现，不会分叉。</p>
     *
     * <p>关键设计（沿用原语义）：</p>
     *   <ul>
     *     <li>主 DDL（CREATE/ADD/DROP）成功才记 success=1，失败记 success=0</li>
     *     <li>COMMENT ON TABLE 和 CREATE INDEX 是「装饰性」操作，
     *         失败不影响主 DDL 已成功的状态，仅记 WARN</li>
     *     <li>这样能区分「建表失败」和「建表成功但注释失败」，不误导运维</li>
     *   </ul>
     */
    void executeDdl(String ddlType, String formKey, Integer version, String tableName, String ddlSql,
                    String tableComment, String triggerSource) {
        try {
            ddlExecutor.execute(ddlSql, tableName, triggerSource);
        } catch (Exception e) {
            log.error("[FormTableManager] DDL 失败: {}", ddlSql, e);
            // 抛出去让上层感知
            throw new RuntimeException("DDL 执行失败: " + e.getMessage(), e);
        }

        // CREATE_TABLE 完成后失效缓存，避免下次查表存在性还在返回 false
        if ("CREATE_TABLE".equals(ddlType)) {
            invalidateTableExistsCache(tableName);
        }
        log.info("[FormTableManager] DDL 成功 {}: {}", ddlType, ddlSql);

        // ===== 装饰性 DDL：COMMENT + INDEX（不抛异常，主 DDL 已成功） =====
        if ("CREATE_TABLE".equals(ddlType)) {
            // 20261014-chenweihua: 表注释改发自描述协议（设计 §5.3，验收项 A3）。
            // 原实现直接写表单标题（schema.getFormName()），
            // 「元数据表丢失时凭 obj_description LIKE 'FORMDATA|%' 反推归属」的协议从未落地。
            // 标题不丢：追加在协议尾部 title= 段；反查 SQL 按 split_part 位置取
            // formKey/slug（第 2/3 段），尾部追加段不影响按位置解析。
            String selfDescribing = buildSelfDescribingComment(formKey, version, tableName, tableComment);
            try {
                ddlExecutor.execute(
                    "COMMENT ON TABLE " + quoteIdent(tableName) + " IS '"
                        + escapeSqlString(selfDescribing) + "'",
                    tableName, triggerSource
                );
            } catch (Exception ce) {
                log.warn("[FormTableManager] 加表注释失败 (主 DDL 已成功): table={}, err={}",
                    tableName, ce.getMessage());
            }
        }
        if ("CREATE_TABLE".equals(ddlType)) {
            // 建索引（如果还没建过，IF NOT EXISTS 兜底）
            for (String idxSql : generateIndexSqls(tableName)) {
                try {
                    ddlExecutor.execute(idxSql, tableName, triggerSource);
                } catch (Exception ie) {
                    log.warn("[FormTableManager] 建索引失败 (主 DDL 已成功): sql={}, err={}",
                        idxSql, ie.getMessage());
                }
            }
        }
    }

    /**
     * 20261014-chenweihua: 自描述表注释（设计文档 §5.3，验收项 A3）
     *
     * <p>格式：{@code FORMDATA|formKey=fd_6|slug=fd_6|rev=1|oid=28461|driver=form-physical-table/2.0|title=报销单}
     * 用途：元数据表丢失时，运维可凭 {@code obj_description(c.oid) LIKE 'FORMDATA|%'} 反查表的归属，
     * 第 2/3 段分别是 formKey 与 slug。</p>
     *
     * <p>实现取舍：</p>
     * <ul>
     *   <li>slug 用 formKey —— 本实现的表名就是 {@code fe_frm_<formKey>_v<n>}，
     *       formKey 即业务对象名，不值得再维护一份 slug 映射；</li>
     *   <li>oid 取 {@code pg_class.oid}，查询失败降级为 0 —— oid 在协议里是冗余指纹
     *       （表就在那里），不该让「拿不到 oid」把整条注释拖没；</li>
     *   <li>title 段放最后：反查 SQL 按 split_part <b>位置</b>取值，
     *       标题含任意字符（含 | 与 =）都不影响解析。</li>
     * </ul>
     */
    private String buildSelfDescribingComment(String formKey, Integer version, String tableName, String formTitle) {
        long oid = 0L;
        try {
            Long o = jdbcTemplate.queryForObject(
                "SELECT oid FROM pg_class WHERE relname = ?", Long.class, tableName);
            if (o != null) {
                oid = o;
            }
        } catch (Exception e) {
            log.debug("[FormTableManager] 取表 oid 失败（注释降级 oid=0）: table={}, err={}",
                tableName, e.getMessage());
        }
        StringBuilder sb = new StringBuilder(72)
            .append("FORMDATA|formKey=").append(formKey == null ? "" : formKey)
            .append("|slug=").append(formKey == null ? "" : formKey)
            .append("|rev=").append(version == null ? 0 : version)
            .append("|oid=").append(oid)
            .append("|driver=form-physical-table/2.0");
        if (formTitle != null && !formTitle.isBlank()) {
            sb.append("|title=").append(formTitle.trim());
        }
        return sb.toString();
    }

    /**
     * 增量加列（diff schema）
     */
    void syncAddColumnsIfNeeded(FrmPhysicalTablePO existing, FormSchema schema) {
        if (schema.getFields() == null || schema.getFields().isEmpty()) return;
        List<FrmFieldMetaPO> existingFields = fieldMetaMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmFieldMetaPO>()
                .eq("table_id", existing.getId())
        );
        Set<String> existingCols = existingFields.stream()
            .map(FrmFieldMetaPO::getDbColumn)
            .collect(Collectors.toSet());
        for (FormSchema.FieldSchema f : schema.getFields()) {
            String dbCol = COLUMN_PREFIX + sanitizeFieldName(f.getFieldName());
            if (existingCols.contains(dbCol)) continue;
            String addSql = generateAddColumnSql(existing.getTableName(), f);
            executeDdl("ADD_COLUMN", existing.getFormKey(), existing.getFormVersion(),
                existing.getTableName(), addSql, null);

            FrmFieldMetaPO fm = new FrmFieldMetaPO();
            fm.setTableId(existing.getId());
            fm.setFieldName(f.getFieldName());
            fm.setDbColumn(dbCol);
            fm.setDbType(f.getDbType());
            fm.setDbLength(f.getDbLength());
            fm.setDbDecimal(f.getDbDecimal());
            fm.setNullable(f.getNullable() != null && f.getNullable() == 1 ? (short) 1 : (short) 0);
            fm.setDbComment(f.getTitle());
            fm.setDefaultValue(f.getDefaultValue());
            fm.setOrdinal(existingFields.size() + 1);
            fm.setWidgetType(f.getWidgetType());
            // 20261013-chenweihua（B1/F1.2）：ADD COLUMN 的新字段一律 ACTIVE
            fm.setLifecycle(FieldLifecycle.ACTIVE.name());
            fm.setCreatedTime(LocalDateTime.now());
            fieldMetaMapper.insert(fm);
        }
        // 清除字段缓存
        fieldMetaCache.remove(existing.getTableName());
    }

    // ===================== 字段生命周期（B1 / F1.4） =====================

    /**
     * 20261013-chenweihua: 识别退役字段（方案 §6.1 / §6.3）
     *
     * <p>物理列<b>永不 DROP</b>。组件从设计器删掉后：
     * ① 旧 schema 里有、新 schema 里没有 ⇒ lifecycle 置 RETIRED
     * ② 列本身保留，数据保留
     * ③ 用户重新拖入同名字段（同 field 名）⇒ 自动复活为 ACTIVE，历史值立即可见</p>
     *
     * <p><b>🔴 判据必须是「前后快照的差集」，不是任何单边计数</b>。
     * 曾 tempting 的错误口径是 {@code addedFields = schema字段数 - 物理列数}：
     * 在增量场景下这个差恒为 0（DDL 完成时 schema 与物理列必然相等），
     * 会让人误以为「没有任何字段变化」而跳过退役识别。
     * 真实值只能由 oldSchema 与 newSchema 两个快照对比得出。</p>
     *
     * @return 被置为 RETIRED 的字段名列表（供元数据落库）
     */
    static List<String> markRetiredFields(FormSchema oldSchema, FormSchema newSchema) {
        List<String> retired = new ArrayList<>();
        if (oldSchema == null || oldSchema.getFields() == null
            || newSchema == null || newSchema.getFields() == null) {
            return retired;
        }
        Set<String> newFieldNames = newSchema.getFields().stream()
            .map(FormSchema.FieldSchema::getFieldName)
            .collect(Collectors.toSet());
        for (FormSchema.FieldSchema of : oldSchema.getFields()) {
            if (of.getFieldName() != null && !newFieldNames.contains(of.getFieldName())) {
                retired.add(of.getFieldName());
            }
        }
        return retired;
    }

    /**
     * 20261013-chenweihua: 同步字段 lifecycle（退役 + 复活）
     *
     * <p>在增量同步路径（表已存在）调用，做两件事：</p>
     * <ol>
     *   <li>新 schema 里没有、但元数据里有的字段 ⇒ 置 RETIRED（组件已删，列保留）</li>
     *   <li>新 schema 里又出现、且当前是 RETIRED 的字段 ⇒ 置回 ACTIVE（用户重新拖入，复活）</li>
     * </ol>
     *
     * <p><b>为什么复活要显式做</b>：不复活的话，用户删了组件又拖回来，
     * 字段永远停在 RETIRED，前端按 lifecycle 过滤就会一直看不到这个字段 ——
     * 在用户看来就是「拖回来了但还是不能用」，且没有任何报错。</p>
     *
     * <p>DISABLED 是<b>人工</b>状态，不参与自动流转：
     * 自动同步若把它改回 ACTIVE，会让运维「停用某字段」的操作被下次保存悄悄撤销。
     * 所以只处理 RETIRED ⇄ ACTIVE 这一条边。</p>
     */
    void syncFieldLifecycles(FrmPhysicalTablePO existing, FormSchema newSchema) {
        if (existing == null || newSchema == null || newSchema.getFields() == null) {
            return;
        }
        List<FrmFieldMetaPO> metas = fieldMetaMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmFieldMetaPO>()
                .eq("table_id", existing.getId())
        );
        if (metas == null || metas.isEmpty()) {
            return;
        }

        Set<String> newFieldNames = newSchema.getFields().stream()
            .map(FormSchema.FieldSchema::getFieldName)
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toSet());

        int retiredCount = 0;
        int revivedCount = 0;
        for (FrmFieldMetaPO meta : metas) {
            if (meta.getFieldName() == null) {
                continue;
            }
            FieldLifecycle current = FieldLifecycle.fromCode(meta.getLifecycle());
            if (!newFieldNames.contains(meta.getFieldName())) {
                // 组件已从设计器删除 → 退役（列保留）
                if (current == FieldLifecycle.ACTIVE) {
                    updateFieldLifecycle(meta.getId(), FieldLifecycle.RETIRED);
                    retiredCount++;
                }
            } else if (current == FieldLifecycle.RETIRED) {
                // 用户重新拖入同名字段 → 复活
                updateFieldLifecycle(meta.getId(), FieldLifecycle.ACTIVE);
                revivedCount++;
            }
        }
        if (retiredCount > 0 || revivedCount > 0) {
            fieldMetaCache.remove(existing.getTableName());
            log.info("[FormTableManager] 字段生命周期同步 formKey={}, version={}, 退役={}, 复活={}",
                existing.getFormKey(), existing.getFormVersion(), retiredCount, revivedCount);
        }
    }

    /**
     * 20261013-chenweihua: 更新单个字段的生命周期
     *
     * <p>用 JdbcTemplate 直写而不是 MP 的 updateById：这里只需要改一个列，
     * 走 MP 会把整行所有字段都带上（updated_time 等），并发下反而互相覆盖。</p>
     */
    private void updateFieldLifecycle(Long metaId, FieldLifecycle lifecycle) {
        jdbcTemplate.update(
            "UPDATE fe_frm_field_meta SET lifecycle = ? WHERE id = ?",
            lifecycle.name(), metaId
        );
    }

    // ===================== 工具方法 =====================

    /**
     * 表名生成：fe_frm_<formKey>_<version>（限长 60，加 4 字符 hash 后缀防冲突）
     */
    public static String generateTableName(String formKey, int version) {
        String safeKey = sanitizeFormKey(formKey);
        String base = TABLE_PREFIX + safeKey + "_v" + version;
        if (base.length() <= MAX_TABLE_NAME_LEN) {
            return base.toLowerCase();
        }
        // 超长截断 + 4 字符 hash
        String hash = shortHash(formKey + "_v" + version);
        int keep = MAX_TABLE_NAME_LEN - hash.length() - 1;
        return (base.substring(0, keep) + "_" + hash).toLowerCase();
    }

    /**
     * formKey 校验 + 截断（保留 [a-zA-Z0-9_]）
     * 注：static 包装方法，方便外部调用避免 sanitize 后还查不到缓存
     */
    public static String sanitizeFormKeyStatic(String formKey) {
        return sanitizeFormKey(formKey);
    }

    /**
     * formKey 校验 + 截断（保留 [a-zA-Z0-9_]）
     *
     * 防碰撞设计：
     *   - 如果 cleaned 全是下划线（即原 formKey 全部是非 ASCII 字符），
     *     不同原 formKey 可能 collapse 到同一个 cleaned。
     *   - 在尾部追加 4 字符 hash 后缀（基于原 formKey），保证可读性的同时避免碰撞。
     */
    public static String sanitizeFormKey(String formKey) {
        if (formKey == null || formKey.isBlank()) {
            throw new IllegalArgumentException("formKey 不能为空");
        }
        String cleaned = formKey.replaceAll("[^a-zA-Z0-9_]", "_");
        // 全是非 ASCII 字符 → 加 hash 后缀防撞
        if (cleaned.matches("^_+$")) {
            cleaned = cleaned + shortHash(formKey).toLowerCase();
        }
        if (cleaned.length() > MAX_FORM_KEY_LEN) {
            cleaned = cleaned.substring(0, MAX_FORM_KEY_LEN);
        }
        if (PG_RESERVED.contains(cleaned.toLowerCase())) {
            cleaned = "f_" + cleaned;
            // 总长度再检查一次
            if (cleaned.length() > MAX_FORM_KEY_LEN) {
                cleaned = cleaned.substring(0, MAX_FORM_KEY_LEN);
            }
        }
        return cleaned.toLowerCase();
    }

    /**
     * 字段名校验
     */
    public static String sanitizeFieldName(String name) {
        if (name == null || !FIELD_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("非法字段名: " + name);
        }
        if (PG_RESERVED.contains(name.toLowerCase())) {
            return "f_" + name;
        }
        return name;
    }

    /**
     * MessageDigest 实例复用以减少 MD5 创建开销（ThreadLocal）
     * MessageDigest 不是线程安全的，ThreadLocal 保证线程安全。
     */
    private static final ThreadLocal<MessageDigest> MD5_DIGEST = ThreadLocal.withInitial(() -> {
        try {
            return MessageDigest.getInstance("MD5");
        } catch (Exception e) {
            return null;
        }
    });

    /**
     * 短 hash（4 字符 hex）
     */
    static String shortHash(String input) {
        MessageDigest md = MD5_DIGEST.get();
        if (md == null) return "0000";
        try {
            md.reset();
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return Integer.toHexString(Math.abs(java.nio.ByteBuffer.wrap(hash).getInt())).substring(0, 4);
        } catch (Exception e) {
            return "0000";
        }
    }

    /**
     * 标识符加引号（防 SQL 注入 + PG 大小写敏感）
     */
    public static String quoteIdent(String ident) {
        return "\"" + ident.replace("\"", "\"\"") + "\"";
    }

    /**
     * 20261018-chenweihua-安全整改（L-2）：DDL 字符串字面量的唯一构造入口。
     *
     * <p><b>原实现的隐式前提</b>：把 {@code '} 翻倍成 {@code ''} 是否安全，取决于
     * 服务端 {@code standard_conforming_strings}。该 GUC 在 PG 9.1 起默认为 on，
     * 此时普通字符串里没有转义序列，翻倍就是完整答案；但一旦有人把它改成 off
     * （部分 MySQL 兼容迁移会这么设），反斜杠重新变成转义符，翻倍不再充分。
     * 也就是说这段代码的安全性建立在一句「没人动过服务端配置」上，而代码里看不出来。</p>
     *
     * <p><b>本方法怎么把它变成显式约束</b>：保留翻倍，同时直接拒绝含反斜杠与 NUL 的输入。
     * 无论服务端 GUC 处于什么状态，能进到这里的值都不含反斜杠，翻倍即完备。
     * 表单字段默认值、COMMENT 文案里出现反斜杠不是合法业务输入，
     * 因此拒绝不会误伤正常表单。</p>
     *
     * @param value 原始值，null 落 NULL
     * @return 完整的 SQL 字面量（含两侧单引号）
     * @throws IllegalArgumentException 值含反斜杠或 NUL 时抛出（fail-closed）
     */
    public static String stringLiteral(String value) {
        if (value == null) {
            return "NULL";
        }
        return "'" + escapeSqlString(value) + "'";
    }

    /**
     * 20260724-新增：从 formKey 反推 formId
     *
     * formKey 约定：
     *   - form_design 来源：  fd_<formId>           → "123"
     *   - fe_wf_model 来源：  m_<modelKeyHash>      → null（无法反推）
     *
     * @return formId 字符串；反推不出返回 null
     */
    public static String extractFormIdFromFormKey(String formKey) {
        if (formKey == null || formKey.isBlank()) return null;
        if (formKey.startsWith("fd_")) {
            return formKey.substring(3);
        }
        return null;
    }

    /**
     * 字符串值转义（不含两侧引号，由调用方自行包裹）
     *
     * <p>20261018-chenweihua-安全整改（L-2）：在翻倍之外显式拒绝反斜杠与 NUL。
     * 翻倍是否充分取决于服务端 {@code standard_conforming_strings}，把它关掉时
     * 反斜杠会重新成为转义符；这里让含反斜杠的值直接进不来，该前提就不再成立。</p>
     */
    static String escapeSqlString(String s) {
        if (s == null) {
            return "";
        }
        if (s.indexOf('\\') >= 0 || s.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("DDL 字符串字面量不接受反斜杠或 NUL 字符");
        }
        return s.replace("'", "''");
    }

    /**
     * 表名简化（去掉前缀和下划线版本号，给 UNIQUE 约束名用）
     */
    static String simpleTableNameSuffix(String tableName) {
        String t = tableName.toLowerCase();
        if (t.startsWith(TABLE_PREFIX)) t = t.substring(TABLE_PREFIX.length());
        t = t.replaceAll("[^a-z0-9]", "");
        if (t.length() > 20) t = t.substring(0, 20);
        return t;
    }

    /**
     * 检查物理表是否存在
     */
    public boolean checkTableExists(String tableName) {
        try {
            Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_tables WHERE schemaname = 'public' AND tablename = ?",
                Integer.class,
                tableName.toLowerCase()
            );
            return count != null && count > 0;
        } catch (Exception e) {
            log.warn("[FormTableManager] 检查表存在失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 带缓存的 checkTableExists
     *
     * 适用场景：ReportService 一次性遍历所有物理表时，频繁查 pg_tables 是浪费。
     * 5 分钟 TTL 足以让 DDL 创建新表的"瞬时不一致"得到修复。
     *
     * @return true=表存在
     */
    public boolean checkTableExistsCached(String tableName) {
        long now = System.currentTimeMillis();
        if (now > tableExistsCacheExpireAt) {
            // 过期清空（避免 stale false）
            tableExistsCache.clear();
            tableExistsCacheExpireAt = now + TABLE_EXISTS_CACHE_TTL_MS;
        }
        Boolean cached = tableExistsCache.get(tableName);
        if (cached != null) {
            return cached;
        }
        boolean exists = checkTableExists(tableName);
        tableExistsCache.put(tableName, exists);
        return exists;
    }

    /**
     * DDL 完成后失效缓存（避免 false negative）
     */
    public void invalidateTableExistsCache(String tableName) {
        if (tableName != null) {
            tableExistsCache.remove(tableName);
        }
    }

    /**
     * 整体清空（refreshCache 时调用）
     */
    public void invalidateTableExistsCacheAll() {
        tableExistsCache.clear();
        tableExistsCacheExpireAt = 0L;
    }

    // ===================== 归档能力（B9 / F9.3） =====================

    /**
     * 20261013-chenweihua: 把物理表转为只读（归档）
     *
     * <p><b>为什么需要</b>（方案 RK1）：一版本一表 ⇒ 100 表单 × 10 版本 = 1000 张表。
     * 老版本的表几乎不再写入，但它们仍占着连接、索引、备份体积与运维注意力。
     * 归档把老版本表置为只读，让它「还在、能查、但不参与写入路径」。</p>
     *
     * <p><b>🔴 为什么不用 DROP / RENAME / 移走物理文件</b>：
     * 那三种做法都会让历史数据变得难以访问，而历史数据正是归档要保护的东西。
     * 只读是唯一「不丢信息」的收敛方式。</p>
     *
     * <p><b>实现方式</b>：PG 没有「表级只读」开关（{@code ALTER TABLE ... SET READ ONLY}
     * 不存在，那是 MySQL 的表空间属性）。PG 的等价物是<b>触发器</b>：
     * 在 INSERT/UPDATE/DELETE 上挂一个抛异常的 BEFORE 触发器。
     * 相比 REVOKE 权限，触发器的优势是<b>对超级用户也生效</b> ——
     * 本项目连接用的就是 postgres 超级用户，REVOKE 对它形同虚设。</p>
     *
     * @param tableName 物理表名
     * @return 是否成功转为只读
     */
    public boolean archiveTable(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName 不能为空");
        }
        if (!checkTableExists(tableName)) {
            throw new IllegalArgumentException("物理表不存在，无法归档: " + tableName);
        }
        String qTable = quoteIdent(tableName);
        String triggerName = quoteIdent("trg_frm_readonly_" + shortHash(tableName));
        try {
            // DROP TRIGGER IF EXISTS + CREATE TRIGGER 组合 = 幂等：
            // 重复归档同一张表不会报「触发器已存在」
            ddlExecutor.execute("DROP TRIGGER IF EXISTS " + triggerName + " ON " + qTable,
                tableName, JdbcTemplateDdlExecutor.TRIGGER_MANUAL);
            ddlExecutor.execute(
                "CREATE TRIGGER " + triggerName + " BEFORE INSERT OR UPDATE OR DELETE ON " + qTable
                    + " FOR EACH ROW EXECUTE FUNCTION fe_frm_reject_write()",
                tableName, JdbcTemplateDdlExecutor.TRIGGER_MANUAL);
            log.info("[FormTableManager] 表已归档为只读 table={}", tableName);
            return true;
        } catch (Exception e) {
            log.error("[FormTableManager] 归档失败 table={}: {}", tableName, e.getMessage());
            return false;
        }
    }

    /**
     * 20261013-chenweihua: 解除只读（取消归档）
     *
     * <p>与 {@link #archiveTable} 对称。保留它不是为了「归档错了能改」，
     * 而是因为归档是<b>可逆操作</b>这一点本身能降低运维的心理负担 ——
     * 一个不敢执行的操作，没人敢执行第一次。</p>
     */
    public boolean unarchiveTable(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName 不能为空");
        }
        if (!checkTableExists(tableName)) {
            throw new IllegalArgumentException("物理表不存在，无法取消归档: " + tableName);
        }
        try {
            ddlExecutor.execute(
                "DROP TRIGGER IF EXISTS " + quoteIdent("trg_frm_readonly_" + shortHash(tableName))
                    + " ON " + quoteIdent(tableName),
                tableName, JdbcTemplateDdlExecutor.TRIGGER_MANUAL);
            log.info("[FormTableManager] 表已取消归档 table={}", tableName);
            return true;
        } catch (Exception e) {
            log.error("[FormTableManager] 取消归档失败 table={}: {}", tableName, e.getMessage());
            return false;
        }
    }

    /**
     * 20261013-chenweihua: 判断表是否已归档（只读）
     */
    public boolean isTableArchived(String tableName) {
        if (tableName == null || tableName.isBlank() || !checkTableExists(tableName)) {
            return false;
        }
        try {
            Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_trigger WHERE tgname = ? AND NOT tgisinternal",
                Integer.class, "trg_frm_readonly_" + shortHash(tableName));
            return cnt != null && cnt > 0;
        } catch (Exception e) {
            log.warn("[FormTableManager] 检查归档状态失败 table={}: {}", tableName, e.getMessage());
            return false;
        }
    }

    /**
     * 20261013-chenweihua: 按「保留最近 N 个版本」批量归档
     *
     * @param formKey       表单 key
     * @param keepRecentN   保留最近的几个版本不归档；≤0 表示全部归档
     * @return 实际归档的表名列表
     */
    public List<String> archiveOldVersions(String formKey, int keepRecentN) {
        List<String> archived = new ArrayList<>();
        if (formKey == null || formKey.isBlank()) {
            throw new IllegalArgumentException("formKey 不能为空");
        }
        String safeKey = sanitizeFormKey(formKey);
        List<FrmPhysicalTablePO> all = physicalTableMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", safeKey)
                .orderByDesc("form_version")
        );
        if (all == null || all.isEmpty()) {
            return archived;
        }
        // 按版本倒序，跳过最近 keepRecentN 个
        int toArchive = all.size() - Math.max(keepRecentN, 0);
        for (int i = toArchive; i < all.size(); i++) {
            FrmPhysicalTablePO po = all.get(i);
            if (po.getTableName() != null && archiveTable(po.getTableName())) {
                archived.add(po.getTableName());
            }
        }
        log.info("[FormTableManager] 批量归档完成 formKey={}, 保留最近 {} 个版本, 归档 {} 张表",
            safeKey, keepRecentN, archived.size());
        return archived;
    }

    /**
     * schema 字段 → List<Map>（用于 JSONB 存储）
     */
    private List<Map<String, Object>> serializeSchemaFields(FormSchema schema) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (schema.getFields() != null) {
            for (FormSchema.FieldSchema f : schema.getFields()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("fieldName", f.getFieldName());
                m.put("title", f.getTitle());
                m.put("widgetType", f.getWidgetType());
                m.put("dbType", f.getDbType());
                m.put("dbLength", f.getDbLength());
                m.put("dbDecimal", f.getDbDecimal());
                m.put("nullable", f.getNullable());
                list.add(m);
            }
        }
        return list;
    }

    /**
     * widget 类型 → DB 类型（静态方法，供 FormSchemaParser 调用）
     *
     * <p>20261013-重构为四级查找，替代原来「精确键 → 驼峰转下划线 → 兜底」三级：</p>
     * <ol>
     *   <li>精确键命中静态表</li>
     *   <li>驼峰转下划线后命中（兼容 snake_case 调用方）</li>
     *   <li>前缀规则命中（WIDGET_PREFIX_RULES，覆盖 el* / *Editor / *Tree 等家族）</li>
     *   <li>兜底 JSONB</li>
     * </ol>
     *
     * <p>🔴 前缀规则必须排在驼峰转换之前。原实现的驼峰兜底
     * {@code elTreeSelect → el_tree_select} 生成的是一个静态表里根本不存在的键，
     * 等于无效容错；真正的解法是按前缀判断控件家族。</p>
     *
     * <p>⚠️ 本方法只吃 widgetType 单参。控件内部的 props.type 语义
     * （如 input + props.type=textarea 实为长文本）由 FormSchemaParser 的
     * {@code resolveDbType(widgetType, propsType)} 处理。</p>
     */
    public static String[] widgetToDbType(String widgetType) {
        return widgetToDbType(widgetType, null);
    }

    /**
     * widget 类型 + props.type → DB 类型。
     *
     * <p>20261013-新增。实测发现 form-create 的 input 控件用 props.type 区分形态：
     * {@code type=input} + {@code props.type=textarea} 是多行文本，
     * 按 VARCHAR(255) 建列会把长文本截断。</p>
     *
     * @param widgetType 控件注册名，如 elTreeSelect
     * @param propsType  控件内部 props.type，如 textarea / password / datetimerange
     * @return [dbType, length, decimal]
     */
    public static String[] widgetToDbType(String widgetType, String propsType) {
        if (widgetType == null || widgetType.isBlank()) {
            return WIDGET_TO_DB_TYPE.get("default");
        }

        // 第0 级：props.type 语义特判（优先于 widgetType 默认语义）
        String[] byProps = resolveByPropsType(widgetType, propsType);
        if (byProps != null) {
            return byProps;
        }

        // 第 1~2 级：精确键 + 驼峰转下划线
        String[] t = WIDGET_TO_DB_TYPE.get(widgetType);
        if (t != null) return t;
        String lower = widgetType.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
        t = WIDGET_TO_DB_TYPE.get(lower);
        if (t != null) return t;

        // 第 3 级：前缀规则
        String[] byPrefix = matchPrefixRule(widgetType);
        if (byPrefix != null) {
            log.info("[FormTableManager] 控件 {} 未在映射表精确命中，按前缀规则推断为 {}",
                widgetType, byPrefix[0]);
            return byPrefix;
        }

        // 第 4 级：兜底 JSONB（宁可建列失败也不静默截断）
        log.warn("[FormTableManager] ⚠ 控件类型 {} 未识别，兜底落JSONB。"
            + "请在 WIDGET_TO_DB_TYPE 或 WIDGET_PREFIX_RULES 中补充该控件。", widgetType);
        return WIDGET_TO_DB_TYPE.get("default");
    }

    /**
     * props.type 语义特判（widgetToDbType 的第 0 级）。
     *
     * <p>返回 null 表示不特判，交给后续查找。</p>
     */
    private static String[] resolveByPropsType(String widgetType, String propsType) {
        if (propsType == null || propsType.isBlank()) {
            return null;
        }
        // form-create 的 input 靠 props.type 切换形态（实测 10 个 input 里有 3 个是 textarea、3 个是 password）
        if ("input".equals(widgetType)) {
            if ("textarea".equals(propsType) || "text".equals(propsType)) {
                return new String[]{"TEXT", "0", "0"};
            }
            if ("password".equals(propsType)) {
                return new String[]{"VARCHAR", "255", "0"};
            }
            return null;
        }
        // datePicker 靠 props.type 区分单值 / 区间（实测有 datetimerange）
        if ("datePicker".equals(widgetType)) {
            if (propsType.endsWith("range")) {
                // 区间选择返回 [start, end] 二元数组 ⇒ JSONB
                return new String[]{"JSONB", "0", "0"};
            }
            if (propsType.startsWith("date") && !propsType.contains("time")) {
                return new String[]{"DATE", "0", "0"};
            }
            return new String[]{"TIMESTAMP", "0", "0"};
        }
        // timePicker 同理
        if ("timePicker".equals(widgetType)) {
            if (propsType.endsWith("range")) {
                return new String[]{"JSONB", "0", "0"};
            }
            return new String[]{"TIME", "0", "0"};
        }
        return null;
    }

    /**
     * 家族规则匹配：按「包含」语义 + 权重优先选取。
     *
     * <p>20261013-三次真实失败后定稿的算法。演进过程值得留着，因为每个坑都不是显而易见的：</p>
     * <ol>
     *   <li>v1 只做 startsWith → {@code someRichEditorPro} 漏（家族名在中间）</li>
     *   <li>v2 改成首尾双向 → {@code dateRangeX} 漏（尾部还有版本后缀）</li>
     *   <li>v3 改成 contains → {@code el}(2字符) 变成万能捕获，
     *       把 {@code editor}(6) 等精确规则全盖掉</li>
     *   <li>v4 = contains + 权重优先 ⇒ 精确家族赢，纯兜底只在无其他规则时生效</li>
     * </ol>
     *
     * <p>同权重时取 key 更长的（{@code DateTime} > {@code Date}），
     * 保证 dateTimePickerX 不会被判成 DATE。</p>
     */
    private static String[] matchPrefixRule(String widgetType) {
        String bestKey = null;
        String[] bestVal = null;
        int bestWeight = -1;
        for (Map.Entry<String, String[]> e : WIDGET_PREFIX_RULES.entrySet()) {
            String key = e.getKey();
            if (!widgetType.contains(key)) {
                continue;
            }
            int weight = RULE_WEIGHT.getOrDefault(key, 50);
            boolean better = weight > bestWeight
                || (weight == bestWeight && bestKey != null && key.length() > bestKey.length());
            if (better) {
                bestKey = key;
                bestVal = e.getValue();
                bestWeight = weight;
            }
        }
        return bestVal;
    }

    /**
     * 用于 JSONB 等复杂类型存储
     */
    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }
}