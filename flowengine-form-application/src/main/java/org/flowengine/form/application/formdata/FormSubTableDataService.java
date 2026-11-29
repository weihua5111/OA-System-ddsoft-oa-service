package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261003-G2 行级子表物理化 —— 子表数据读写（级联保存/回填）
 *
 * 职责（单一）：
 *   1. saveSubTables：全量替换保存（先 DELETE 行级数据，再批量 INSERT，row_no 从 0 递增）
 *   2. loadSubTables：按 row_no 升序读取并回填（去 f_ 前缀、去系统列、JSONB 反序列化）
 *   3. toSubRowValue：子表行 → 表单数据结构（纯函数，便于单测）
 *
 * 设计要点：
 *   - 触发条件：schema 含 physical=true 字段
 *   - 全量替换语义：与主表 JSONB 全量覆盖一致，天然幂等、无残留行
 *   - JSONB 业务字段：写入前 Jackson 序列化为字符串（PG jsonb 列直接收 string 字面量）
 *   - 读取容错：查询失败仅 WARN 跳过该字段（保留主表值）；正常查询无记录回填空数组（清空语义）
 *   - 不触碰主表 JSONB 保存路径：子表字段在保存主表时已被调用方剔除
 *
 * @author chenweihua
 */
@Service
public class FormSubTableDataService {

    private static final Logger log = LoggerFactory.getLogger(FormSubTableDataService.class);

    private static final String INSERT_SQL =
        "INSERT INTO %s (inst_id, step_id, form_key, form_version, row_no, %s, "
        + "create_by, create_time, update_by, update_time, del_flag, tenant_id) "
        // 20261129 P0-4：原实现把 tenant_id 硬编码为 0（bigint 时代遗留），
        // 现行列为 varchar(20) 且默认租户为 000000，导致子表行带错租户、主表带租户时读不回来。
        + "VALUES (?, ?, ?, ?, ?, %s, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP, 0, ?)";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    /** 静态 JSON 解析器（纯函数路径 toSubRowValue 反序列化 PGobject 用，线程安全） */
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    @Autowired
    public FormSubTableDataService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 全量替换保存子表数据（DELETE + batch INSERT，同一事务）
     *
     * @param schema   表单 schema（physical 字段定义）
     * @param instId   实例 ID
     * @param stepId   步骤 ID
     * @param formData 表单数据（physical 字段的值 = 子表行数组或 null）
     * @param operator 操作人（审计）
     */
    public void saveSubTables(FormSchema schema, String instId, String stepId,
                              Map<String, Object> formData, String operator) {
        for (FormSchema.FieldSchema field : FormSubTableManagerService.physicalFields(schema)) {
            String subName = FormSubTableManagerService.generateSubTableName(
                schema.getFormKey(), field.getFieldName(), schema.getFormVersion());
            List<Object> rows = toRows(formData.get(field.getFieldName()));
            // 先删后插：全量替换语义（无级联依赖、无外键，直接 DELETE）
            // 20261129 P0-4：先删后插必须限定租户，否则知道 inst_id 就能删跨租户子表行。
            jdbcTemplate.update("DELETE FROM " + FormTableManagerService.quoteIdent(subName)
                + " WHERE inst_id = ? AND step_id = ? AND tenant_id = ?",
                instId, stepId, TenantHelper.getTenantIdOrDefault());
            if (rows.isEmpty()) {
                continue;
            }
            String bizCols = bizColumns(field);
            String placeholders = placeholders(field);
            String sql = String.format(INSERT_SQL, FormTableManagerService.quoteIdent(subName),
                bizCols, placeholders);
            String execBy = operator == null ? "system" : operator;
            List<Object[]> batch = new ArrayList<>(rows.size());
            int rowNo = 0;
            for (Object rowObj : rows) {
                @SuppressWarnings("unchecked")
                Map<String, Object> row = (Map<String, Object>) rowObj;
                Object[] params = new Object[8 + field.getSubFields().size()];
                params[0] = instId;
                params[1] = stepId;
                params[2] = schema.getFormKey();
                params[3] = schema.getFormVersion();
                params[4] = rowNo++;
                int idx = 5;
                for (FormSchema.FieldSchema s : field.getSubFields()) {
                    params[idx++] = serializeBizValue(row.get(s.getFieldName()));
                }
                params[params.length - 3] = execBy;
                params[params.length - 2] = execBy;
                params[params.length - 1] = TenantHelper.getTenantIdOrDefault();
                batch.add(params);
            }
            jdbcTemplate.batchUpdate(sql, batch);
            log.info("[FormSubTable] 子表保存完成: table={}, rows={}", subName, rows.size());
        }
    }

    /**
     * 读取子表数据并回填（按 row_no 升序）。
     * 语义：有记录回填数组；无记录回填空数组（让「清空明细」可表达，调用方据此覆盖主表历史
     * JSONB 残留）；查询失败（表缺失等）catch 跳过该字段、不放 key（保留主表原值，安全兜底）。
     */
    public Map<String, Object> loadSubTables(FormSchema schema, String instId, String stepId) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (FormSchema.FieldSchema field : FormSubTableManagerService.physicalFields(schema)) {
            String subName = FormSubTableManagerService.generateSubTableName(
                schema.getFormKey(), field.getFieldName(), schema.getFormVersion());
            try {
                List<Map<String, Object>> list = jdbcTemplate.queryForList(
                    "SELECT * FROM " + FormTableManagerService.quoteIdent(subName)
                        + " WHERE inst_id = ? AND step_id = ? AND del_flag = 0 AND tenant_id = ?"
                        + " ORDER BY row_no ASC",
                    instId, stepId, TenantHelper.getTenantIdOrDefault());
                result.put(field.getFieldName(),
                    list.isEmpty() ? new ArrayList<>() : list.stream()
                        .map(FormSubTableDataService::toSubRowValue)
                        .toList());
            } catch (Exception e) {
                log.warn("[FormSubTable] 子表读取失败（跳过该字段）: field={}, err={}", field.getFieldName(), e.getMessage());
            }
        }
        return result;
    }

    // ===================== 行数据转换（纯函数） =====================

    /**
     * 子表 DB 行 → 表单数据结构：
     *   - 去 f_ 前缀还原字段名
     *   - 剔除系统列（inst_id/step_id/form_key/form_version/row_no/create_by/create_time/update_by/update_time/del_flag/tenant_id/id）
     *   - JSONB 业务值反序列化为 JSON 结构
     */
    static Map<String, Object> toSubRowValue(Map<String, Object> dbRow) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : dbRow.entrySet()) {
            // 列名大小写敏感（建表走 quoteIdent 保留原样），不做 toLowerCase
            String key = e.getKey();
            if (SYSTEM_COLUMNS.contains(key)) {
                continue;
            }
            String fieldName = key.startsWith(FormSubTableManagerService.COLUMN_PREFIX)
                ? key.substring(FormSubTableManagerService.COLUMN_PREFIX.length()) : key;
            out.put(fieldName, normalizeBizValue(e.getValue()));
        }
        return out;
    }

    /** 系统列集合：子表行回填时剔除（与 DELETE 条件列一致） */
    static final Set<String> SYSTEM_COLUMNS = buildSystemColumns();

    private static Set<String> buildSystemColumns() {
        Set<String> s = new java.util.HashSet<>();
        s.add("id");
        s.add("inst_id");
        s.add("step_id");
        s.add("form_key");
        s.add("form_version");
        s.add("row_no");
        s.add("create_by");
        s.add("create_time");
        s.add("update_by");
        s.add("update_time");
        s.add("del_flag");
        s.add("tenant_id");
        return s;
    }

    /** JSONB 值：PGobject（jsonb 列）反序列化为 JSON 结构；TIMESTAMP 转字符串；其余原样 */
    private static Object normalizeBizValue(Object v) {
        if (v instanceof org.postgresql.util.PGobject) {
            String raw = ((org.postgresql.util.PGobject) v).getValue();
            if (raw == null) {
                return null;
            }
            try {
                return JSON_MAPPER.readValue(raw, Object.class);
            } catch (Exception e) {
                return raw; // 解析失败回退原始字符串
            }
        }
        if (v instanceof Timestamp) {
            return ((Timestamp) v).toLocalDateTime().toString().replace('T', ' ');
        }
        if (v instanceof LocalDateTime) {
            return ((LocalDateTime) v).toString().replace('T', ' ');
        }
        return v;
    }

    /** JSONB 写入前序列化：字符串/数字/布尔原样传入（PG jsonb 接受字面量），数组/对象转 JSON 字符串 */
    private Object serializeBizValue(Object v) {
        if (v == null || v instanceof String || v instanceof Number
            || v instanceof Boolean || v instanceof Character) {
            return v;
        }
        try {
            return objectMapper.writeValueAsString(v);
        } catch (Exception e) {
            log.warn("[FormSubTable] 字段序列化失败（按字符串写入）: {}", e.getMessage());
            return "\"" + String.valueOf(v).replace("\"", "\\\"") + "\"";
        }
    }

    // ===================== SQL 片段（与 buildSubColumns 列序一致） =====================

    private static String bizColumns(FormSchema.FieldSchema field) {
        StringBuilder sb = new StringBuilder();
        for (FormSchema.FieldSchema s : field.getSubFields()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            // 列名必须 quoteIdent：子表建表走同一函数保留原始大小写（如 camelCase 字段 goodsName
            // → 列 "f_goodsName"），INSERT 不加引号会被 PG 折叠成小写而报「列不存在」
            sb.append(FormTableManagerService.quoteIdent(FormSubTableManagerService.COLUMN_PREFIX
                + FormTableManagerService.sanitizeFieldName(s.getFieldName())));
        }
        return sb.toString();
    }

    private static String placeholders(FormSchema.FieldSchema field) {
        return "?, ".repeat(field.getSubFields().size())
            .replaceAll(", $", "");
    }

    private static List<Object> toRows(Object value) {
        if (value == null || !(value instanceof List)) {
            return new ArrayList<>();
        }
        return new ArrayList<>((List<?>) value);
    }
}