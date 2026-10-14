package org.flowengine.database.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261013-chenweihua: PostgreSQL 建表 DDL 生成器（F4.1）。
 *
 * <h2>为什么需要它</h2>
 * <p>原 {@code SqlEditorServiceImpl.getTableDDL()} 只实现了 MySQL 的
 * {@code SHOW CREATE TABLE}，PostgreSQL 走 else 分支<b>直接返回 null</b>。
 * 而本项目主库就是 PostgreSQL ⇒ <b>PG 用户拿不到任何 DDL</b>，
 * 「查看建表语句」按钮在主库上是个死功能。</p>
 *
 * <h2>🔴 为什么不用 {@code pg_get_tabledef}</h2>
 * <p>那是 PG 扩展（pg_tabledef），<b>不一定安装</b>。本类只查
 * {@code information_schema}（SQL 标准，PG 9.3+ 必然支持）与
 * {@code pg_catalog} 内置视图。</p>
 *
 * <h2>类型还原（最容易写错的地方）</h2>
 * <p>🔴 关键：<b>不要手工拼 {@code data_type + character_maximum_length}</b>。
 * PG 的 {@code information_schema.columns.data_type} 给出的是
 * {@code character varying} 而不是 {@code varchar}，长度在另一个字段，
 * {@code numeric(18,4)} 的精度又在另外两个字段 —— 拼起来必然错。
 * 本类统一用 {@code format_type(atttypid, atttypmod)} 取 PG 自己认定的规范写法，
 * 它对 {@code varchar(64)}、{@code numeric(18,4)}、{@code integer[]}、
 * {@code USER-DEFINED} 类型都能给出正确结果。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Component
public class PostgresDdlGenerator {

    /** schema 缺省值 */
    private static final String DEFAULT_SCHEMA = "public";

    /**
     * 20261013-chenweihua: 生成建表 DDL。
     *
     * @param jdbc   连到目标库的 JdbcTemplate
     * @param schema schema 名，null 取 public
     * @param table  表名
     * @return 可直接执行的 CREATE TABLE 语句；表不存在时返回带说明的文本
     */
    public String generate(JdbcTemplate jdbc, String schema, String table) {
        String sch = (schema == null || schema.isBlank()) ? DEFAULT_SCHEMA : schema;

        // 🔴 表名直接进系统目录查询：这里必须是可信输入。
        //    调用方（Controller）已用 IdentifierValidator 校验过；
        //    且 information_schema 查询本身是参数化的，不构成注入面。
        List<Map<String, Object>> tableRows = jdbc.queryForList(
                "SELECT obj_description(c.oid) AS comment "
                        + "FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                        + "WHERE n.nspname = ? AND c.relname = ? AND c.relkind = 'r'",
                sch, table);
        if (tableRows.isEmpty()) {
            return "-- 表 " + sch + "." + table + " 不存在或不是普通表";
        }
        String tableComment = tableRows.get(0).get("comment") == null
                ? null : String.valueOf(tableRows.get(0).get("comment"));

        StringBuilder ddl = new StringBuilder();

        //🔴 序列必须<b>先于</b>建表语句输出。
        // 实测：pg_get_expr 会把自增列的默认值渲染成
        //   nextval('fe_frm_field_meta_id_seq'::regclass)
        // 若只输出 CREATE TABLE，生成的 DDL 里引用了一个从未被创建的序列，
        // 执行时报「关系 "xxx_id_seq" 不存在」—— DDL 看起来完全正常，一执行就炸。
        List<String> sequences = queryOwnedSequences(jdbc, sch, table);
        if (!sequences.isEmpty()) {
            for (String seq : sequences) {
                ddl.append(seq).append(";\n");
            }
            ddl.append("\n");
        }

        ddl.append("CREATE TABLE ").append(quoteIdent(table)).append(" (\n");

        List<ColumnMeta> columns = queryColumns(jdbc, sch, table);
        if (columns.isEmpty()) {
            return "-- 表 " + sch + "." + table + " 没有可见列";
        }

        List<String> lines = new ArrayList<>();
        for (ColumnMeta col : columns) {
            lines.add("  " + renderColumn(col));
        }
        // 约束
        for (String constraint : queryConstraints(jdbc, sch, table)) {
            lines.add("  " + constraint);
        }
        ddl.append(String.join(",\n", lines)).append("\n);");

        // 索引单独成句（CREATE TABLE 里不能内联非主键索引）
        List<String> indexes = queryIndexes(jdbc, sch, table);
        if (!indexes.isEmpty()) {
            ddl.append("\n\n");
            for (String idx : indexes) {
                ddl.append(idx).append(";\n");
            }
        }

        // 注释
        if (tableComment != null && !tableComment.isBlank()) {
            ddl.append("\nCOMMENT ON TABLE ").append(quoteIdent(table))
                    .append(" IS ").append(quoteLiteral(tableComment)).append(";\n");
        }
        for (ColumnMeta col : columns) {
            if (col.comment != null && !col.comment.isBlank()) {
                ddl.append("COMMENT ON COLUMN ").append(quoteIdent(table)).append(".")
                        .append(quoteIdent(col.name)).append(" IS ")
                        .append(quoteLiteral(col.comment)).append(";\n");
            }
        }
        return ddl.toString();
    }

    // ==================== 元数据查询 ====================

    /** 列元数据 */
    private static final class ColumnMeta {
        String name;
        /** PG 规范类型写法，如 varchar(64) / numeric(18,4) / integer[] */
        String type;
        boolean nullable;
        String defaultValue;
        String comment;
    }

    private List<ColumnMeta> queryColumns(JdbcTemplate jdbc, String schema, String table) {
        //🔴 用 format_type 而不是 information_schema 的 data_type 字段：
        //    后者对 varchar 只给 "character varying"，长度与精度分散在多个字段，
        //    手工拼接极易漏（numeric 的 precision/scale 就在另外两个字段）。
        String sql = "SELECT a.attname AS name, "
                + "       format_type(a.atttypid, a.atttypmod) AS type, "
                + "       NOT a.attnotnull AS nullable, "
                + "       pg_get_expr(d.adbin, d.adrelid) AS default_value, "
                + "       col_description(c.oid, a.attnum) AS comment "
                + "FROM pg_attribute a "
                + "JOIN pg_class c ON c.oid = a.attrelid "
                + "JOIN pg_namespace n ON n.oid = c.relnamespace "
                + "LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum "
                + "WHERE n.nspname = ? AND c.relname = ? AND a.attnum > 0 AND NOT a.attisdropped "
                + "ORDER BY a.attnum";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, schema, table);
        List<ColumnMeta> result = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            ColumnMeta col = new ColumnMeta();
            col.name = String.valueOf(row.get("name"));
            col.type = String.valueOf(row.get("type"));
            col.nullable = Boolean.TRUE.equals(row.get("nullable"));
            col.defaultValue = row.get("default_value") == null
                    ? null : String.valueOf(row.get("default_value"));
            col.comment = row.get("comment") == null ? null : String.valueOf(row.get("comment"));
            result.add(col);
        }
        return result;
    }

    private List<String> queryConstraints(JdbcTemplate jdbc, String schema, String table) {
        // 🔴 用 pg_get_constraintdef 而不是自己拼：它输出的是 PG 认定的规范写法，
        //    对复合主键、外键的列顺序、ON DELETE 动作都能正确还原。
        //
        // 🔴 20261014-chenweihua 修复：**必须排除 contype='n'（NOT NULL 约束）**。
        //    pg_get_constraintdef 对 NOT NULL 返回的是 `NOT NULL id` —— 这是**列约束**的写法，
        //    而这里把它当**表级约束**拼进 CREATE TABLE 的约束行 ⇒ 生成
        //        CREATE TABLE t ("id" bigint NOT NULL, ..., NOT NULL id, PRIMARY KEY (id));
        //    语法非法，整段 DDL 无法回放（只能看不能执行）。
        //    而 NOT NULL 已由 renderColumn 在列定义内联输出（`"id" bigint NOT NULL`），
        //    再输出一次本就是重复；排除后 DDL 才既正确又不冗余。
        String sql = "SELECT pg_get_constraintdef(c.oid) AS def "
                + "FROM pg_constraint c "
                + "JOIN pg_class t ON t.oid = c.conrelid "
                + "JOIN pg_namespace n ON n.oid = t.relnamespace "
                + "WHERE n.nspname = ? AND t.relname = ? AND c.contype <> 'n' "
                + "ORDER BY c.contype, c.conname";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, schema, table);
        List<String> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Object def = row.get("def");
            if (def != null) {
                result.add(String.valueOf(def));
            }
        }
        return result;
    }

    private List<String> queryIndexes(JdbcTemplate jdbc, String schema, String table) {
        // ⚠️ 排除主键索引：pg_get_indexdef 会把它输出成
        //    "CREATE UNIQUE INDEX xxx ON t USING btree (...)"，
        //    而主键已在 CREATE TABLE 里以约束形式出现，重复输出会让生成的 DDL 无法执行。
        String sql = "SELECT indexdef FROM pg_indexes "
                + "WHERE schemaname = ? AND tablename = ? "
                + "AND indexname NOT IN (SELECT conname FROM pg_constraint "
                + "                       WHERE contype = 'p' AND conrelid = "
                + "                       (quote_ident(?)||'.'||quote_ident(?))::regclass) "
                + "ORDER BY indexname";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, schema, table, schema, table);
        List<String> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Object def = row.get("indexdef");
            if (def != null) {
                // 🔴 去掉表名上的 schema 限定，让生成的 DDL 与 CREATE TABLE 保持一致。
                // 实测 pg_get_indexdef 的输出是：
                //     CREATE INDEX idx_x ON public.fe_frm_field_meta USING btree (f_a)
                // 索引名本身不带 schema（CREATE INDEX 会把索引建在被索引表所在的 schema），
                // 但 ON 后面的表名带了。若原样输出，整段 DDL 就<b>硬绑死在 public</b>：
                // 换schema 执行时索引仍会建到 public 上并与原表索引重名，
                // 报「relation already exists」—— 实测踩过。
                // 去掉限定后，DDL 的所有对象都由 search_path 决定，可整体搬到别的 schema。
                result.add(stripSchemaQualifier(String.valueOf(def), schema));
            }
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 去掉 DDL 片段中指向本表的 schema 限定。
     *
     * <p>只处理 {@code ON <schema>.<table>} 与 {@code <schema>.<table>} 两种形态，
     * 且只替换<b>恰好等于本 schema</b> 的前缀 —— 指向别的 schema 的表（如外键引用的
     * {@code public.fe_frm_physical_table}）必须保留限定，否则引用会指错对象。</p>
     */
    private String stripSchemaQualifier(String ddlFragment, String schema) {
        if (schema == null || schema.isBlank()) {
            return ddlFragment;
        }
        // 同时处理 ON public.tbl 与 "public".tbl 两种写法
        return ddlFragment
                .replace("ON " + schema + ".", "ON ")
                .replace(" \"" + schema + "\".", " ")
                .replace("." + schema + ".", ".");
    }

    /**
     * 20261013-chenweihua: 取该表<b>独占拥有</b>的序列（serial / bigserial 列）。
     *
     * <p>🔴 只取 {@code dep.d} 为 true 的序列：那是真正「属于这张表」的序列
     * （由 {@code serial} / {@code bigserial} 自动创建并被该表依赖）。
     * 若把 schema 下所有序列都捞进来，会生成一堆与本表无关的 CREATE SEQUENCE，
     * 而且这些序列名在目标库里很可能已存在，执行直接失败。</p>
     *
     * <p>注意：identity 列（{@code GENERATED ALWAYS AS IDENTITY}）的默认值
     * 不走序列，这里不会重复输出；两者在 PG 里是互斥的建表方式。</p>
     */
    private List<String> queryOwnedSequences(JdbcTemplate jdbc, String schema, String table) {
        String sql = "SELECT sequence_name FROM information_schema.sequences s "
                + "JOIN pg_class seqc ON seqc.relname = s.sequence_name "
                + "JOIN pg_namespace seqn ON seqn.oid = seqc.relnamespace AND seqn.nspname = s.sequence_schema "
                + "JOIN pg_depend dep ON dep.objid = seqc.oid AND dep.deptype = 'a' "
                + "JOIN pg_class t ON t.oid = dep.refobjid "
                + "JOIN pg_namespace tn ON tn.oid = t.relnamespace "
                + "WHERE tn.nspname = ? AND t.relname = ? "
                + "ORDER BY s.sequence_name";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, schema, table);
        List<String> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Object name = row.get("sequence_name");
            if (name != null) {
                result.add("CREATE SEQUENCE " + quoteIdent(String.valueOf(name)));
            }
        }
        return result;
    }

    // ==================== 渲染 ====================

    private String renderColumn(ColumnMeta col) {
        StringBuilder sb = new StringBuilder();
        sb.append(quoteIdent(col.name)).append(" ").append(col.type);
        if (!col.nullable) {
            sb.append(" NOT NULL");
        }
        if (col.defaultValue != null && !col.defaultValue.isBlank()) {
            sb.append(" DEFAULT ").append(col.defaultValue);
        }
        return sb.toString();
    }

    /**
     * 🔴 标识符转义：内部出现的双引号翻倍。
     *
     * <p>不加引号时 PG 会把大写标识符折叠成小写，导致生成的 DDL
     * 建出来的表/列名与原表不一致（对 {@code fe_frm_*} 这类小写表无影响，
     * 但对历史遗留的混合大小写表就是致命的）。</p>
     */
    private String quoteIdent(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    /** 字面量转义：单引号翻倍 */
    private String quoteLiteral(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    /**
     * 20261013-chenweihua: 类型名归一化（供单测与调用方参考）。
     *
     * <p>本类生成 DDL 时<b>不需要</b>这个方法 —— 因为直接用了
     * {@code format_type}，拿到的一���是 PG 的规范写法。
     * 这里只把「展示用」的 SQL 简化掉 schema 前缀，
     * 让生成的 DDL 更接近人写的样子。</p>
     */
    public String simplifyIndexDef(String indexDef) {
        if (indexDef == null) {
            return null;
        }
        return indexDef.replaceAll("(?i)\\s+USING\\s+btree", "")
                .replaceAll("(?i)\\s+USING\\s+gin", "")
                .replaceAll("(?i)\\s+USING\\s+gist", "");
    }
}