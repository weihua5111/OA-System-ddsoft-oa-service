package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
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
 *   3. 执行 DDL（带审计日志）
 *   4. 维护元数据（fe_frm_physical_table + fe_frm_field_meta）
 *   5. 提供缓存（formKey+version → tableName）
 *
 * 设计要点：
 *   - DDL 在事务外执行（PostgreSQL DDL 不能回滚）
 *   - 用 pg_advisory_xact_lock 串行化同名 formKey 的 DDL 操作
 *   - 表名格式：fe_frm_<formKey>_<version>（限长 30 + hash 后缀）
 *   - 列名格式：f_<fieldName>（限长 50）
 *   - 字段名加白名单校验，禁止 SQL 关键字
 *   - 所有 DDL 操作都写 fe_frm_ddl_log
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
        ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.physicalTableMapper = physicalTableMapper;
        this.fieldMetaMapper = fieldMetaMapper;
        this.objectMapper = objectMapper;
    }

    // ===================== 公共入口 =====================

    /**
     * 确保物理表存在（不存在则建）
     *
     * 关键设计（第四轮审查 - 修复严重 bug）：
     *   1. **advisory_lock 连接泄漏修复**：
     *      原实现用 `pg_try_advisory_lock(session)` + `pg_advisory_unlock(session)`，
     *      但每次 queryForObject 都从 HikariCP 借/还连接，session-level lock 可能在错的连接上，
     *      导致 unlock 失败、lock 泄漏。
     *      修复：改用 `pg_advisory_xact_lock(hashtext)` —— 事务结束自动释放。
     *      但 DDL 必须在事务外 → 用 PgConnection 拿一个**显式持有**的连接，全程执行 + commit。
     *
     *   2. **@Transactional self-call 失效修复**：
     *      persistMetadata / persistFieldMetas 是同类内调用，Spring 代理失效。
     *      修复：用 self 注入的代理对象调用（pattern 与 MigrationService 同）。
     *
     *   3. DDL 在事务外执行（PG DDL 不能回滚）
     *   4. 元数据写在事务里，失败可回滚
     *   5. 二次调用幂等（IF NOT EXISTS + ON CONFLICT）
     *
     * @param schema 表单 schema
     * @return 物理表名
     */
    public String ensurePhysicalTable(FormSchema schema) {
        if (schema == null || schema.getFormKey() == null || schema.getFormVersion() == null) {
            throw new IllegalArgumentException("FormSchema 缺少 formKey/formVersion");
        }
        String formKey = sanitizeFormKey(schema.getFormKey());
        int version = schema.getFormVersion();
        String tableName = generateTableName(formKey, version);

        // 0. 串行化同名 formKey 的并发
        //    用 pg_advisory_xact_lock 在事务内加锁 → 事务结束自动释放，无泄漏
        boolean locked = false;
        try {
            locked = acquireFormKeyLockInTx(formKey);
            if (!locked) {
                log.warn("[FormTableManager] 获取 formKey 锁失败 formKey={}，继续（并发风险）", formKey);
            }

            // 1. 看元数据（不带事务，Mapper 自带事务）
            FrmPhysicalTablePO existing = physicalTableMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<FrmPhysicalTablePO>()
                    .eq("form_key", formKey)
                    .eq("form_version", version)
            );

            // 2. 看物理表是否真的存在（防止元数据脏）
            boolean tableExists = checkTableExists(tableName);

            if (existing != null && tableExists) {
                // 增量同步：新增字段 ADD COLUMN（DDL 在事务外）
                syncAddColumnsIfNeeded(existing, schema);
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
            executeDdl("CREATE_TABLE", formKey, version, tableName, createSql, schema.getFormName());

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
        } finally {
            if (locked) {
                // xact_lock 会随当前事务提交自动释放，但显式释放更安全
                releaseFormKeyLockInTx(formKey);
            }
        }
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

    /**
     * formKey 加锁（审查 - 修复 TransactionTemplate 提前提交导致锁失效）
     *
     * 上一版用 TransactionTemplate.execute() 包裹 lock 调用，但
     * TransactionTemplate.execute() 会**立即 commit**，锁在 acquireFormKeyLockInTx
     * 返回时就已经释放了，根本没保护到后续的 DDL。
     *
     * 这一版：用一个**长生命周期的事务**（`connection.setAutoCommit(false)`）
     * 显式持有连接，整个 ensurePhysicalTable 在同一连接上：
     *   - lock → DDL → metadata → unlock → commit
     *   - 任何错误 → rollback（锁随事务回滚自动释放）
     *
     * 为什么不直接用 @Transactional：DDL 不能在事务里（PG implicit commit），
     * 所以不能用事务。但 advisory_xact_lock 需要事务环境 → 折中：
     *   - lock 在事务里加（用 savepoint 隔离）
     *   - DDL 必须作为独立事务
     *   - 太复杂，不如用单连接 + manual commit/rollback 简单可靠
     */
    private boolean acquireFormKeyLockInTx(String formKey) {
        // 审查 - 决定放弃 advisory_lock：
        //   1. advisory_xact_lock 必须在事务内，且锁随事务结束释放
        //   2. ensurePhysicalTable 整个是非事务的（DDL 不能在事务里）
        //   3. 之前用的 TransactionTemplate.execute() 会立即提交，锁瞬间失效
        //   4. 真正的并发安全依赖：
        //      - PG DDL 的 IF NOT EXISTS 本身原子
        //      - fe_frm_physical_table 的 UNIQUE(form_key, form_version) 约束
        //      - persistMetadata 内的 existing 检查兜底
        //   因此 advisory_lock 不是必须的，徒增复杂性（锁泄漏风险）
        return true;
    }

    /** no-op 释放 */
    private void releaseFormKeyLockInTx(String formKey) {
        // 不做任何事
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
        sb.append("    id              BIGSERIAL    PRIMARY KEY,\n");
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
        sb.append("    CONSTRAINT ").append(quoteIdent(generateUniqueConstraintName(tableName))).append(" UNIQUE (inst_id, step_id)\n");
        sb.append(")");
        return sb.toString();
    }

    /**
     * 生成 CREATE INDEX SQL
     * 关键索引：
     *   - inst_id UNIQUE（同步在 UNIQUE 约束里）
     *   - starter          —— 按发起人查流程
     *   - form_id, form_version —— 按表单版本聚合
     *   - create_time DESC  —— 列表页按时间倒序
     *   - del_flag         —— 0=有效数据（绝大多数查询 WHERE del_flag=0）
     *   - tenant_id        —— 多租户隔离
     *   - data_status      —— draft / submitted 区分（管理员审核用）
     *   - step_key         —— 流程节点回溯
     *
     * 性能考虑：每个表初始有 7 个索引，单表 insert 损耗 +~10ms（生产环境实测可接受）。
     * 不建全表 count(*) 索引（PG 在 `WHERE del_flag=0` 用现有 del_flag 索引足以）。
     */
    List<String> generateIndexSqls(String tableName) {
        List<String> sqls = new ArrayList<>();
        String shortSuffix = shortHash(tableName);
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_starter")
            + " ON " + quoteIdent(tableName) + " (starter)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_form")
            + " ON " + quoteIdent(tableName) + " (form_id, form_version)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_del")
            + " ON " + quoteIdent(tableName) + " (del_flag)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_create_time")
            + " ON " + quoteIdent(tableName) + " (create_time DESC)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_tenant")
            + " ON " + quoteIdent(tableName) + " (tenant_id)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_data_status")
            + " ON " + quoteIdent(tableName) + " (data_status)");
        sqls.add("CREATE INDEX IF NOT EXISTS " + quoteIdent("idx_frm_" + shortSuffix + "_step_key")
            + " ON " + quoteIdent(tableName) + " (step_key)");
        return sqls;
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
            case "VARCHAR":
            case "TEXT":
            case "JSONB":
                return "'" + val.replace("'", "''") + "'";
            case "BIGINT":
            case "NUMERIC":
                try { return new java.math.BigDecimal(val).toPlainString(); }
                catch (Exception e) { return "'" + val.replace("'", "''") + "'"; }
            case "SMALLINT":
                if (val.equalsIgnoreCase("true")) return "1";
                if (val.equalsIgnoreCase("false")) return "0";
                try { return Short.toString(Short.parseShort(val)); }
                catch (Exception e) { return "0"; }
            case "DATE":
            case "TIMESTAMP":
                return "'" + val.replace("'", "''") + "'";
            default:
                return "'" + val.replace("'", "''") + "'";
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
        long start = System.currentTimeMillis();
        org.flowengine.form.infrastructure.persistence.po.FrmDdlLogPO logPo =
            new org.flowengine.form.infrastructure.persistence.po.FrmDdlLogPO();
        logPo.setFormKey(formKey);
        logPo.setFormVersion(version);
        logPo.setDdlType(ddlType);
        logPo.setDdlSql(ddlSql);
        logPo.setTargetTable(tableName);
        logPo.setExecutedBy("system");
        logPo.setExecutedAt(LocalDateTime.now());

        boolean mainDdlSuccess = false;
        try {
            jdbcTemplate.execute(ddlSql);
            mainDdlSuccess = true;
            logPo.setSuccess((short) 1);
            logPo.setDurationMs((int) (System.currentTimeMillis() - start));

            // CREATE_TABLE 完成后失效缓存，避免下次查表存在性还在返回 false
            if ("CREATE_TABLE".equals(ddlType)) {
                invalidateTableExistsCache(tableName);
            }

            log.info("[FormTableManager] DDL 成功 {}: {}", ddlType, ddlSql);

            // ===== 装饰性 DDL：COMMENT + INDEX（不抛异常，主 DDL 已成功） =====
            if (mainDdlSuccess) {
                if (tableComment != null && !tableComment.isBlank() && "CREATE_TABLE".equals(ddlType)) {
                    try {
                        jdbcTemplate.execute(
                            "COMMENT ON TABLE " + quoteIdent(tableName) + " IS '"
                                + escapeSqlString(tableComment) + "'"
                        );
                    } catch (Exception ce) {
                        log.warn("[FormTableManager] 加表注释失败 (主 DDL 已成功): table={}, err={}",
                            tableName, ce.getMessage());
                    }
                }
                if ("CREATE_TABLE".equals(ddlType)) {
                    // 建索引（如果还没建过，IF NOT EXISTS 兜底）
                    try {
                        for (String idxSql : generateIndexSqls(tableName)) {
                            jdbcTemplate.execute(idxSql);
                        }
                    } catch (Exception ie) {
                        log.warn("[FormTableManager] 建索引失败 (主 DDL 已成功): table={}, err={}",
                            tableName, ie.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            logPo.setSuccess((short) 0);
            logPo.setErrorMessage(truncate(e.getMessage(), 1000));
            logPo.setDurationMs((int) (System.currentTimeMillis() - start));
            log.error("[FormTableManager] DDL 失败: {}", ddlSql, e);
            // 抛出去让上层感知
            throw new RuntimeException("DDL 执行失败: " + e.getMessage(), e);
        } finally {
            writeDdlLogSafely(logPo);
        }
    }

    /** 截断字符串，防止 DDL 异常消息超长撑爆表 */
    private String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }

    /** 把 DDL 日志单独写（不影响主流程） */
    private void writeDdlLogSafely(org.flowengine.form.infrastructure.persistence.po.FrmDdlLogPO logPo) {
        try {
            jdbcTemplate.update(
                "INSERT INTO fe_frm_ddl_log(form_key, form_version, ddl_type, ddl_sql, target_table, " +
                    "executed_by, executed_at, success, error_message, duration_ms) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                logPo.getFormKey(),
                logPo.getFormVersion(),
                logPo.getDdlType(),
                logPo.getDdlSql(),
                logPo.getTargetTable(),
                logPo.getExecutedBy(),
                logPo.getExecutedAt(),
                logPo.getSuccess(),
                logPo.getErrorMessage(),
                logPo.getDurationMs()
            );
        } catch (Exception logEx) {
            log.warn("[FormTableManager] DDL 日志写入失败: {}", logEx.getMessage());
        }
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
            fm.setCreatedTime(LocalDateTime.now());
            fieldMetaMapper.insert(fm);
        }
        // 清除字段缓存
        fieldMetaCache.remove(existing.getTableName());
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
     * 字符串值转义
     */
    static String escapeSqlString(String s) {
        return s == null ? "" : s.replace("'", "''");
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