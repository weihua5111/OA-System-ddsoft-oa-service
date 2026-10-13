package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261003-G2 行级子表物理化 —— 子表 DDL 引擎
 *
 * 职责（单一）：
 *   1. 生成子表物理表名 fe_frm_&lt;formKey&gt;_&lt;field&gt;_v&lt;version&gt;（限长 60）
 *   2. 生成子表 CREATE TABLE / ADD COLUMN SQL（系统列 + f_ 业务列，row_no 行级唯一）
 *   3. 幂等建表 + 列同步（以 fe_frm_sub_table.schema_json 快照比对，快路径零 DDL）
 *   4. 子表登记表 upsert（防重、审计、列漂移检测依据）
 *
 * 设计要点：
 *   - 触发条件：form_content 中 tableForm 组件 rule 顶层 physical:true（扩展点见方案 4.3-C）
 *   - 缺省 physical=false → 旧 JSONB 行为完全不变
 *   - DDL 全量走 IF NOT EXISTS，可重复执行；失败抛 RuntimeException 由上层事务回滚
 *   - 每次 saveFormData 低开销：有 physical 字段时仅一次快照 SELECT
 *   - DDL 审计写入 fe_frm_ddl_log（与主表引擎同表同格式，运维可查）
 *
 * @author chenweihua
 */
@Service
public class FormSubTableManagerService {

    private static final Logger log = LoggerFactory.getLogger(FormSubTableManagerService.class);

    private static final String SUB_TABLE_PREFIX = "fe_frm_";
    private static final int MAX_SUB_TABLE_NAME_LEN = 60;
    /** 保留给 hash 与分隔符的空间（fe_frm_ + hash + _v + version） */
    private static final int HASH_LEN = 4;

    /** 业务列前缀（与主表引擎一致）；因主表 COLUMN_PREFIX 为 private，此处同包复刻 */
    static final String COLUMN_PREFIX = "f_";

    /** 子表登记快照查询：校验是否需要建表/加列 */
    static final String SNAPSHOT_SQL =
        "SELECT table_name, schema_json FROM fe_frm_sub_table WHERE form_key = ? AND form_version = ? AND field_name = ?";

    /** 子表真实列查询：列漂移时确定缺列 */
    static final String COLUMN_SQL =
        "SELECT column_name FROM information_schema.columns WHERE table_name = ?";

    /** 登记表 upsert（幂等：同 form_key+field+version 只登记一次，schema_json 快照随列漂移刷新） */
    private static final String REGISTER_SQL =
        "INSERT INTO fe_frm_sub_table (form_key, field_name, form_version, table_name, status, schema_json, created_by, created_time, updated_by, updated_time) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP) "
        + "ON CONFLICT (form_key, field_name, form_version) DO UPDATE SET "
        + "table_name = EXCLUDED.table_name, schema_json = EXCLUDED.schema_json, "
        + "updated_by = EXCLUDED.updated_by, updated_time = CURRENT_TIMESTAMP";

    /** DDL 审计（与 fe_frm_ddl_log 表结构一致） */
    private static final String DDL_LOG_SQL =
        "INSERT INTO fe_frm_ddl_log(form_key, form_version, ddl_type, ddl_sql, target_table, "
        + "executed_by, executed_at, success, error_message, duration_ms) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public FormSubTableManagerService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    // ===================== 工具方法 =====================

    /**
     * 子表表名生成：fe_frm_<formKey>_<fieldName>_v<version>（限长 60）
     * 超长时截断主体并追加 4 字符 hash 防碰撞（与主表引擎策略一致）
     */
    public static String generateSubTableName(String formKey, String fieldName, int version) {
        String safeKey = FormTableManagerService.sanitizeFormKey(formKey);
        String safeField = FormTableManagerService.sanitizeFieldName(fieldName);
        String base = SUB_TABLE_PREFIX + safeKey + "_" + safeField + "_v" + version;
        if (base.length() <= MAX_SUB_TABLE_NAME_LEN) {
            return base.toLowerCase();
        }
        String hash = FormTableManagerService.shortHash(formKey + "_" + fieldName + "_v" + version);
        int keep = MAX_SUB_TABLE_NAME_LEN - HASH_LEN - 1;
        return (base.substring(0, keep) + "_" + hash).toLowerCase();
    }

    /**
     * 过滤 schema 中 physical=true 的字段（无子表字段时调用方零成本短路）
     */
    public static List<FormSchema.FieldSchema> physicalFields(FormSchema schema) {
        List<FormSchema.FieldSchema> out = new ArrayList<>();
        if (schema == null || schema.getFields() == null) {
            return out;
        }
        for (FormSchema.FieldSchema f : schema.getFields()) {
            if (Boolean.TRUE.equals(f.getPhysical())) {
                out.add(f);
            }
        }
        return out;
    }

    /**
     * 子表列定义：列名 → 完整列 DDL 片段（系统列 + f_ 业务列，保持顺序 = 建表/批量插入顺序）
     * 快照比对与 ADD COLUMN 都基于该列集，单一事实源。
     */
    static LinkedHashMap<String, String> buildSubColumns(FormSchema.FieldSchema field) {
        LinkedHashMap<String, String> cols = new LinkedHashMap<>();
        cols.put("inst_id", "inst_id VARCHAR(64) NOT NULL");
        cols.put("step_id", "step_id VARCHAR(64) NOT NULL");
        cols.put("form_key", "form_key VARCHAR(64) NOT NULL");
        cols.put("form_version", "form_version INT NOT NULL");
        cols.put("row_no", "row_no INT NOT NULL");
        if (field.getSubFields() != null) {
            for (FormSchema.FieldSchema s : field.getSubFields()) {
                cols.put(COLUMN_PREFIX + FormTableManagerService.sanitizeFieldName(s.getFieldName()),
                    buildSubColumnDdl(s));
            }
        }
        cols.put("create_by", "create_by VARCHAR(64)");
        cols.put("create_time", "create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
        cols.put("update_by", "update_by VARCHAR(64)");
        cols.put("update_time", "update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
        cols.put("del_flag", "del_flag SMALLINT NOT NULL DEFAULT 0");
        // 20261013-变更：与主表引擎 FormTableManagerService 对齐为 VARCHAR(20)。
        // 子表列必须与主表同类型，否则子表 INSERT 会因类型不匹配失败。
        cols.put("tenant_id", "tenant_id VARCHAR(20) NOT NULL DEFAULT '000000'");
        return cols;
    }

    /**
     * 单个业务列 DDL（与主表引擎 buildColumnDdl 同款类型映射，保证列类型一致）
     */
    private static String buildSubColumnDdl(FormSchema.FieldSchema s) {
        String colName = FormTableManagerService.quoteIdent(
            COLUMN_PREFIX + FormTableManagerService.sanitizeFieldName(s.getFieldName()));
        int len = s.getDbLength() == null ? -1 : s.getDbLength();
        int dec = s.getDbDecimal() == null ? 0 : s.getDbDecimal();
        StringBuilder sql = new StringBuilder(colName).append(" ");
        switch (s.getDbType() == null ? "VARCHAR" : s.getDbType()) {
            case "VARCHAR":
                sql.append("VARCHAR(").append(clampRange(len, 1, 8192, 255)).append(")");
                break;
            case "TEXT":
            case "DATE":
            case "TIMESTAMP":
            case "JSONB":
            case "BIGINT":
            case "SMALLINT":
                sql.append(s.getDbType());
                break;
            case "NUMERIC":
                int nlen = clampRange(len, 1, 1000, 18);
                sql.append("NUMERIC(").append(nlen).append(",").append(clampRange(dec, 0, nlen, 4)).append(")");
                break;
            default:
                sql.append("VARCHAR(255)");
        }
        sql.append(s.getNullable() != null && s.getNullable() == 0 ? " NOT NULL" : " DEFAULT NULL");
        return sql.toString();
    }

    private static int clampRange(int v, int min, int max, int def) {
        if (v < min || v > max) return def;
        return v;
    }

    /**
     * 子表 CREATE TABLE SQL（IF NOT EXISTS 幂等；row_no 唯一约束防重复行）
     */
    static String generateCreateSubTableSql(String tableName, FormSchema.FieldSchema field) {
        LinkedHashMap<String, String> cols = buildSubColumns(field);
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE IF NOT EXISTS ").append(FormTableManagerService.quoteIdent(tableName)).append(" (\n");
        sb.append("    id BIGSERIAL PRIMARY KEY,\n");
        for (Map.Entry<String, String> e : cols.entrySet()) {
            sb.append("    ").append(e.getValue()).append(",\n");
        }
        String ukName = "uk_sub_" + FormTableManagerService.shortHash(tableName) + "_row";
        sb.append("    CONSTRAINT ").append(FormTableManagerService.quoteIdent(ukName))
          .append(" UNIQUE (inst_id, step_id, row_no)\n");
        sb.append(")");
        return sb.toString();
    }

    // ===================== 主入口 =====================

    /**
     * 确保所有 physical 字段的子表存在、列同步、登记（幂等）
     *
     * 流程（每字段）：
     *   1. 查登记快照 → 列集合与当前一致时直接返回（零 DDL 快路径）
     *   2. 快照缺失/漂移 → CREATE TABLE IF NOT EXISTS（幂等）
     *   3. 快照漂移 → 查真实列，缺列 ADD COLUMN IF NOT EXISTS
     *   4. upsert 登记表快照（刷新 schema_json）
     *
     * @param schema   表单 schema（含 physical 标记）
     * @param operator 操作人（审计）
     */
    public void ensureSubTables(FormSchema schema, String operator) {
        List<FormSchema.FieldSchema> physicals = physicalFields(schema);
        if (physicals.isEmpty()) {
            return;
        }
        String execBy = operator == null ? "system" : operator;
        for (FormSchema.FieldSchema field : physicals) {
            String subName = generateSubTableName(schema.getFormKey(), field.getFieldName(), schema.getFormVersion());
            LinkedHashMap<String, String> expected = buildSubColumns(field);

            // 1. 快照快路径：已登记且列一致 → 零 DDL
            List<Map<String, Object>> snap = jdbcTemplate.queryForList(
                SNAPSHOT_SQL, schema.getFormKey(), schema.getFormVersion(), field.getFieldName());
            if (!snap.isEmpty()) {
                Map<String, Object> row = snap.get(0);
                if (subName.equalsIgnoreCase(String.valueOf(row.get("table_name")))
                    && sameColumns(row.get("schema_json"), expected.keySet())) {
                    continue;
                }
                // 2/3. 快照漂移：确保表存在 → 补齐缺列
                executeSubDdl("CREATE_SUB_TABLE", schema, subName,
                    generateCreateSubTableSql(subName, field), execBy);
                syncMissingColumns(schema, subName, expected, execBy);
            } else {
                // 快照缺失（首次）：全量建表（含全部列），无需再查列
                executeSubDdl("CREATE_SUB_TABLE", schema, subName,
                    generateCreateSubTableSql(subName, field), execBy);
            }
            // 4. 登记快照 upsert
            register(schema, field, subName, expected, execBy);
        }
    }

    /** 快照列集合比对：schema_json 存列名数组，与期望列名集合一致即视为无漂移 */
    private boolean sameColumns(Object schemaJson, Set<String> expected) {
        try {
            @SuppressWarnings("unchecked")
            List<String> snapshot = (List<String>) schemaJson;
            if (snapshot == null) return false;
            return new HashSet<>(snapshot).equals(expected);
        } catch (Exception e) {
            log.warn("[FormSubTable] 快照列比对失败（按漂移处理）: {}", e.getMessage());
            return false;
        }
    }

    /** 查真实列并补齐缺列（IF NOT EXISTS 兜底，重复执行安全） */
    private void syncMissingColumns(FormSchema schema, String subName,
                                    LinkedHashMap<String, String> expected, String execBy) {
        Set<String> actual = new HashSet<>();
        try {
            // 列名保留原始大小写：子表列经 quoteIdent 建表，camelCase 字段即 "f_goodsName"；
            // 若这里 toLowerCase，实际列与含大写字母的期望列恒不等，每次保存都会重复 ALTER
            for (Map<String, Object> c : jdbcTemplate.queryForList(COLUMN_SQL, subName)) {
                actual.add(String.valueOf(c.get("column_name")));
            }
        } catch (Exception e) {
            log.warn("[FormSubTable] 查询子表列失败（跳过列同步）: sub={}, err={}", subName, e.getMessage());
            return;
        }
        Set<String> missing = new HashSet<>(expected.keySet());
        missing.removeAll(actual);
        if (missing.isEmpty()) {
            return;
        }
        for (String col : missing) {
            String ddl = "ALTER TABLE " + FormTableManagerService.quoteIdent(subName)
                + " ADD COLUMN IF NOT EXISTS " + expected.get(col);
            executeSubDdl("ADD_COLUMN_SUB", schema, subName, ddl, execBy);
        }
    }

    /** 登记表 upsert：写入表名 + 列名快照（防字段漂移） */
    private void register(FormSchema schema, FormSchema.FieldSchema field, String subName,
                          LinkedHashMap<String, String> expected, String execBy) {
        String json;
        try {
            json = objectMapper.writeValueAsString(new ArrayList<>(expected.keySet()));
        } catch (Exception e) {
            log.warn("[FormSubTable] 快照序列化失败（登记空快照）: {}", e.getMessage());
            json = "[]";
        }
        jdbcTemplate.update(REGISTER_SQL,
            schema.getFormKey(), field.getFieldName(), schema.getFormVersion(), subName,
            (short) 1, json, execBy, execBy);
    }

    /** 执行子表 DDL + 写 ddl_log 审计（主 DDL 失败抛异常，审计失败仅 WARN） */
    private void executeSubDdl(String ddlType, FormSchema schema, String subName, String ddlSql, String execBy) {
        long start = System.currentTimeMillis();
        short success = 1;
        String errMsg = null;
        try {
            jdbcTemplate.execute(ddlSql);
            log.info("[FormSubTable] DDL 成功 {}: {}", ddlType, ddlSql);
        } catch (Exception e) {
            success = 0;
            errMsg = e.getMessage() == null ? e.toString()
                : (e.getMessage().length() > 1000 ? e.getMessage().substring(0, 1000) : e.getMessage());
            log.error("[FormSubTable] DDL 失败: {}", ddlSql, e);
            throw new RuntimeException("子表 DDL 执行失败: " + e.getMessage(), e);
        } finally {
            try {
                jdbcTemplate.update(DDL_LOG_SQL,
                    schema.getFormKey(), schema.getFormVersion(), ddlType, ddlSql, subName,
                    execBy, LocalDateTime.now(), success, errMsg,
                    (int) (System.currentTimeMillis() - start));
            } catch (Exception le) {
                log.warn("[FormSubTable] DDL 审计写入失败: {}", le.getMessage());
            }
        }
    }
}