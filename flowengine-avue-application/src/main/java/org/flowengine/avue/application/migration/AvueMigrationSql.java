package org.flowengine.avue.application.migration;

import org.flowengine.form.application.formdata.FormTableManagerService;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261003-chenweihua：G1 字段三步迁移的 SQL 生成（纯函数，不碰库）
 * <p>
 * 为什么独立成类而不是写在 Service 里：迁移脚本要"先落盘再执行"，执行失败时
 * 运维必须能拿着记录的 SQL 直接复盘，所以生成过程必须是无副作用、可单独断言的。
 * <p>
 * 三条硬约定（与 AvueMigrationSqlTest 一一对应）：
 * 1. 旧列下线一律 RENAME 成 _arc_&lt;列&gt;_&lt;迁移id&gt; 归档，正向脚本绝不 DROP COLUMN——
 *    数据还在库里，回滚才有东西可恢复；真要清理由运维按归档列定期处置。
 * 2. 每条改物理结构的语句都配一条 fe_frm_field_meta 同步——数据执行器的列白名单完全
 *    来自这张表，元数据与物理列一旦错位，要么查询报列不存在，要么写进已消失的列。
 * 3. 标识符走 quoteIdent 且先过正则校验，类型字面量只认 DDL 引擎那套白名单，
 *    字段名/注释按单引号转义——迁移 SQL 不拼任何未校验的自由文本。
 */
public final class AvueMigrationSql {

    /** 物理表名：DDL 引擎产出的都是小写下划线名，长度上限同 PG 标识符 */
    private static final Pattern TABLE_PATTERN = Pattern.compile("^[a-z_][a-z0-9_]{0,62}$");

    /** 列名：同 FormTableManagerService.FIELD_NAME_PATTERN 加 f_ 前缀后的形态 */
    private static final Pattern COLUMN_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,49}$");

    /** 字段名（写进元数据 field_name 的值，同引擎校验口径） */
    private static final Pattern FIELD_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,40}$");

    /** 类型字面量：只允许白名单 dbType 与可选的 (长度[,小数位]) */
    private static final Pattern TYPE_LITERAL_PATTERN =
            Pattern.compile("^([A-Z]+)(\\((\\d+)(?:,(\\d+))?\\))?$");

    /** dbType 白名单：与 FormTableManagerService.buildColumnDdl 的 switch 分支同源 */
    private static final Pattern DB_TYPE_PATTERN = Pattern.compile("^[A-Z]+$");

    /** 归档列前缀：数据执行器按此识别并排除，防止归档列进白名单 */
    private static final String ARCHIVE_PREFIX = "_arc_";

    private static final String META_TABLE = "fe_frm_field_meta";

    private AvueMigrationSql() {
    }

    // ===================== 改名 / 删字段（旧列下线）=====================

    /**
     * 改名三步：新列 → 数据迁移 → 旧列归档下线
     *
     * @param required 目标字段非空时，数据迁移完再补 SET NOT NULL——
     *                 直接建成 NOT NULL 会让存量行为空的迁移在第一步就失败
     */
    public static List<String> renameForward(String table, long tableId, String oldColumn, String newColumn,
                                            long migrationId, String typeLiteral, String newFieldName,
                                            String newComment, boolean required) {
        validateTable(table);
        validateColumn(oldColumn);
        validateColumn(newColumn);
        validateField(newFieldName);
        validatePositive(migrationId);
        String type = validateTypeLiteral(typeLiteral);
        String tbl = quoted(table);
        String arc = quoted(archiveColumn(oldColumn, migrationId));
        String neu = quoted(newColumn);
        String old = quoted(oldColumn);

        List<String> sqls = new ArrayList<>(5);
        sqls.add("ALTER TABLE " + tbl + " ADD COLUMN IF NOT EXISTS " + neu + " " + type + " DEFAULT NULL");
        sqls.add("UPDATE " + tbl + " SET " + neu + " = " + old + "::" + type + " WHERE " + old + " IS NOT NULL");
        sqls.add("ALTER TABLE " + tbl + " RENAME COLUMN " + old + " TO " + arc);
        if (required) {
            sqls.add("ALTER TABLE " + tbl + " ALTER COLUMN " + neu + " SET NOT NULL");
        }
        sqls.add(metaRenameSql(tableId, oldColumn, newColumn, newFieldName, newComment, type));
        return sqls;
    }

    /**
     * 改名回滚：归档列改回 → 元数据改回 → 新列值倒回 → 新列删除
     * <p>
     * 顺序不能调：数据回到老列之前绝不能 DROP 新列，否则迁移期间新写入的值直接丢。
     */
    public static List<String> renameRollback(String table, long tableId, String oldColumn, String newColumn,
                                              long migrationId, String oldTypeLiteral, String oldFieldName,
                                              String oldComment) {
        validateTable(table);
        validateColumn(oldColumn);
        validateColumn(newColumn);
        validateField(oldFieldName);
        validatePositive(migrationId);
        String type = validateTypeLiteral(oldTypeLiteral);
        String tbl = quoted(table);
        String arc = quoted(archiveColumn(oldColumn, migrationId));
        String old = quoted(oldColumn);
        String neu = quoted(newColumn);

        List<String> sqls = new ArrayList<>(4);
        sqls.add("ALTER TABLE " + tbl + " RENAME COLUMN " + arc + " TO " + old);
        sqls.add(metaRenameSql(tableId, newColumn, oldColumn, oldFieldName, oldComment, type));
        sqls.add("UPDATE " + tbl + " SET " + old + " = " + neu + "::" + type + " WHERE " + neu + " IS NOT NULL");
        sqls.add("ALTER TABLE " + tbl + " DROP COLUMN IF EXISTS " + neu);
        return sqls;
    }

    /**
     * 删字段两步：旧列归档下线 → 元数据删除
     * <p>
     * 元数据必须删：数据执行器的列白名单来自 fe_frm_field_meta，留着这条记录，
     * 列表查询会 SELECT 一个已改名的列，整张表直接报错。
     */
    public static List<String> dropForward(String table, long tableId, String column, long migrationId) {
        validateTable(table);
        validateColumn(column);
        validatePositive(migrationId);
        String tbl = quoted(table);
        return List.of(
                "ALTER TABLE " + tbl + " RENAME COLUMN " + quoted(column)
                        + " TO " + quoted(archiveColumn(column, migrationId)),
                "DELETE FROM " + META_TABLE + " WHERE table_id=" + tableId + " AND db_column=" + literal(column));
    }

    /** 删字段回滚：归档列改回 + 元数据按快照原样插回（id 走序列默认值，不手写 nextval） */
    public static List<String> dropRollback(String table, long tableId, long migrationId, MetaSnapshot snapshot) {
        validateTable(table);
        validatePositive(migrationId);
        require(snapshot != null, "元数据快照缺失");
        String column = snapshot.getDbColumn();
        validateColumn(column);
        return List.of(
                "ALTER TABLE " + quoted(table) + " RENAME COLUMN " + quoted(archiveColumn(column, migrationId))
                        + " TO " + quoted(column),
                metaInsertSql(tableId, snapshot));
    }

    // ===================== 改类型 =====================

    /**
     * 改类型：ALTER COLUMN TYPE ... USING 显式转换
     * <p>
     * 必须带 USING——PG 默认不做 varchar→numeric 这类隐式转换，不写 USING 的
     * ALTER 在存量数据上必然失败；失败会回滚整个事务，列类型保持原样。
     */
    public static List<String> changeTypeForward(String table, long tableId, String column, String newTypeLiteral) {
        validateTable(table);
        validateColumn(column);
        String newType = validateTypeLiteral(newTypeLiteral);
        String quotedColumn = quoted(column);
        return List.of(
                "ALTER TABLE " + quoted(table) + " ALTER COLUMN " + quotedColumn + " TYPE " + newType
                        + " USING " + quotedColumn + "::" + newType,
                metaTypeSql(tableId, column, newType));
    }

    /**
     * 改类型回滚：类型转回去，元数据的 db_type/db_length/db_decimal 同步还原
     * <p>
     * 精度回滚是尽力而为：NUMERIC(18,4) 退到 NUMERIC(10,2) 会截断已在迁移后写入的值，
     * 这一步 PG 无法避免，执行前由调用方向操作者明示。
     */
    public static List<String> changeTypeRollback(String table, long tableId, String column, String oldTypeLiteral) {
        validateTable(table);
        validateColumn(column);
        String oldType = validateTypeLiteral(oldTypeLiteral);
        String quotedColumn = quoted(column);
        return List.of(
                "ALTER TABLE " + quoted(table) + " ALTER COLUMN " + quotedColumn + " TYPE " + oldType
                        + " USING " + quotedColumn + "::" + oldType,
                metaTypeSql(tableId, column, oldType));
    }

    // ===================== 元数据同步 =====================

    /**
     * 改名/回滚共用的元数据同步：列名、字段名、注释、类型四处一起对齐
     */
    private static String metaRenameSql(long tableId, String fromColumn, String toColumn,
                                        String fieldName, String comment, String typeLiteral) {
        Matcher matcher = TYPE_LITERAL_PATTERN.matcher(typeLiteral);
        require(matcher.matches(), "类型字面量非法: " + typeLiteral);
        return "UPDATE " + META_TABLE
                + " SET field_name=" + literal(fieldName)
                + ", db_column=" + literal(toColumn)
                + ", db_type=" + literal(matcher.group(1))
                + ", db_length=" + numericOrNull(lengthOf(matcher))
                + ", db_decimal=" + numericOrNull(decimalOf(matcher))
                + ", db_comment=" + literal(comment)
                + " WHERE table_id=" + tableId + " AND db_column=" + literal(fromColumn);
    }

    /** 类型变更后的元数据同步：db_type / db_length / db_decimal 与物理列一致 */
    private static String metaTypeSql(long tableId, String column, String typeLiteral) {
        Matcher matcher = TYPE_LITERAL_PATTERN.matcher(typeLiteral);
        require(matcher.matches(), "类型字面量非法: " + typeLiteral);
        return "UPDATE " + META_TABLE
                + " SET db_type=" + literal(matcher.group(1))
                + ", db_length=" + numericOrNull(lengthOf(matcher))
                + ", db_decimal=" + numericOrNull(decimalOf(matcher))
                + " WHERE table_id=" + tableId + " AND db_column=" + literal(column);
    }

    /**
     * 删字段回滚的元数据插回：列与顺序都按快照还原，id 与 created_time 交给默认值
     */
    private static String metaInsertSql(long tableId, MetaSnapshot s) {
        require(s.getDbType() != null && DB_TYPE_PATTERN.matcher(s.getDbType()).matches(),
                "快照类型非法: " + s.getDbType());
        return "INSERT INTO " + META_TABLE
                + " (table_id, field_name, db_column, db_type, db_length, db_decimal, nullable,"
                + " db_comment, default_value, ordinal, widget_type)"
                + " VALUES (" + tableId
                + ", " + literal(s.getFieldName())
                + ", " + literal(s.getDbColumn())
                + ", " + literal(s.getDbType())
                + ", " + numericOrNull(s.getDbLength())
                + ", " + numericOrNull(s.getDbDecimal())
                + ", " + (s.getNullable() == null ? 1 : s.getNullable())
                + ", " + literal(s.getDbComment())
                + ", " + literal(s.getDefaultValue())
                + ", " + (s.getOrdinal() == null ? 0 : s.getOrdinal())
                + ", " + literal(s.getWidgetType()) + ")";
    }

    // ===================== 类型字面量 =====================

    /**
     * 由 widgetType + dbType + 长度生成类型字面量，收口规则与
     * FormTableManagerService.buildColumnDdl 逐条对齐：
     * VARCHAR 限 [1,8192] 默认 255、NUMERIC 限 [1,1000]/[0,长度] 默认 18,4、
     * 其余无长度参数、未知类型一律 VARCHAR(255)。
     */
    public static String columnTypeLiteral(String widgetType, String dbType, Integer dbLength) {
        return columnTypeLiteral(widgetType, dbType, dbLength, 0);
    }

    public static String columnTypeLiteral(String widgetType, String dbType, Integer dbLength, Integer dbDecimal) {
        require(dbType == null || DB_TYPE_PATTERN.matcher(dbType).matches(), "数据类型非法: " + dbType);
        String type = dbType == null ? "" : dbType.toUpperCase(java.util.Locale.ROOT);
        return switch (type) {
            case "VARCHAR" -> "VARCHAR(" + clamp(dbLength, 1, 8192, 255) + ")";
            case "TEXT" -> "TEXT";
            case "BIGINT" -> "BIGINT";
            case "NUMERIC" -> {
                int len = clamp(dbLength, 1, 1000, 18);
                int dec = clamp(dbDecimal, 0, len, 4);
                yield "NUMERIC(" + len + "," + dec + ")";
            }
            case "DATE" -> "DATE";
            case "TIMESTAMP" -> "TIMESTAMP";
            case "JSONB" -> "JSONB";
            case "SMALLINT" -> "SMALLINT";
            // 兜底同引擎口径：未知类型当 VARCHAR(255)，widgetType 不参与类型判定
            default -> "VARCHAR(255)";
        };
    }

    /** 已生成的字面量二次校验（不信任任何上游拼好的字符串） */
    private static String validateTypeLiteral(String typeLiteral) {
        require(typeLiteral != null && TYPE_LITERAL_PATTERN.matcher(typeLiteral).matches(),
                "类型字面量非法: " + typeLiteral);
        return typeLiteral;
    }

    private static String lengthOf(Matcher matcher) {
        return matcher.group(3);
    }

    private static String decimalOf(Matcher matcher) {
        return matcher.group(4);
    }

    // ===================== 归档列 =====================

    /**
     * 归档列名：_arc_&lt;原列&gt;_&lt;迁移id&gt;
     * <p>
     * 带迁移 id 而不是只带时间戳后缀，是因为同一列可能被反复改名，
     * 纯前缀会撞已存在的列；id 与记录表主键同源，反查得到是哪次迁移留下的。
     */
    public static String archiveColumn(String column, long migrationId) {
        validateColumn(column);
        validatePositive(migrationId);
        return ARCHIVE_PREFIX + column + "_" + migrationId;
    }

    /** 数据执行器据此把归档列排除在列白名单之外 */
    public static boolean isArchived(String column) {
        return column != null && column.startsWith(ARCHIVE_PREFIX);
    }

    // ===================== 校验与拼接工具 =====================

    private static void validateTable(String table) {
        require(table != null && TABLE_PATTERN.matcher(table).matches(), "物理表名非法: " + table);
    }

    private static void validateColumn(String column) {
        require(column != null && COLUMN_PATTERN.matcher(column).matches(), "物理列名非法: " + column);
    }

    private static void validateField(String fieldName) {
        require(fieldName != null && FIELD_PATTERN.matcher(fieldName).matches(), "字段名非法: " + fieldName);
    }

    private static void validatePositive(long id) {
        require(id > 0, "迁移记录 ID 非法: " + id);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String quoted(String identifier) {
        // 复用 DDL 引擎的标识符引用，全库只此一份口径
        return FormTableManagerService.quoteIdent(identifier);
    }

    /** 字符串字面量：null 落 NULL */
    private static String literal(String value) {
        // 20261018-chenweihua-安全整改（L-2）：收敛到 DDL 引擎的字面量构造，
        // 由它统一拒绝反斜杠/NUL，把「standard_conforming_strings 保持 on」
        // 这个隐式前提换成显式约束。与 quoted() 的复用同一份思路。
        return FormTableManagerService.stringLiteral(value);
    }

    private static String numericOrNull(Integer value) {
        return value == null ? "NULL" : String.valueOf(value);
    }

    private static String numericOrNull(String value) {
        return value == null ? "NULL" : value;
    }

    /** 夹取区间，null 或越界用 fallback（同引擎 clampRange） */
    private static int clamp(Integer value, int min, int max, int fallback) {
        if (value == null) {
            return fallback;
        }
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    /**
     * 删字段回滚要还原的元数据快照（迁移前从 fe_frm_field_meta 读出）
     */
    public static class MetaSnapshot {
        private String fieldName;
        private String dbColumn;
        private String dbType;
        private Integer dbLength;
        private Integer dbDecimal;
        private Integer nullable;
        private String dbComment;
        private String defaultValue;
        private Integer ordinal;
        private String widgetType;

        public String getFieldName() {
            return fieldName;
        }

        public MetaSnapshot setFieldName(String fieldName) {
            this.fieldName = fieldName;
            return this;
        }

        public String getDbColumn() {
            return dbColumn;
        }

        public MetaSnapshot setDbColumn(String dbColumn) {
            this.dbColumn = dbColumn;
            return this;
        }

        public String getDbType() {
            return dbType;
        }

        public MetaSnapshot setDbType(String dbType) {
            this.dbType = dbType;
            return this;
        }

        public Integer getDbLength() {
            return dbLength;
        }

        public MetaSnapshot setDbLength(Integer dbLength) {
            this.dbLength = dbLength;
            return this;
        }

        public Integer getDbDecimal() {
            return dbDecimal;
        }

        public MetaSnapshot setDbDecimal(Integer dbDecimal) {
            this.dbDecimal = dbDecimal;
            return this;
        }

        public Integer getNullable() {
            return nullable;
        }

        public MetaSnapshot setNullable(Integer nullable) {
            this.nullable = nullable;
            return this;
        }

        public String getDbComment() {
            return dbComment;
        }

        public MetaSnapshot setDbComment(String dbComment) {
            this.dbComment = dbComment;
            return this;
        }

        public String getDefaultValue() {
            return defaultValue;
        }

        public MetaSnapshot setDefaultValue(String defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public Integer getOrdinal() {
            return ordinal;
        }

        public MetaSnapshot setOrdinal(Integer ordinal) {
            this.ordinal = ordinal;
            return this;
        }

        public String getWidgetType() {
            return widgetType;
        }

        public MetaSnapshot setWidgetType(String widgetType) {
            this.widgetType = widgetType;
            return this;
        }
    }
}
