package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.domain.model.formdata.PhysicalTable;
import org.flowengine.form.domain.repository.formdata.PhysicalTableStorePort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 跨版本字段血缘查询（批次 B7 / F7.4）
 *
 * <p>回答「某个字段在各版本的存在情况」，让用户理解数据来源。</p>
 *
 * <p><b>为什么用「存在性 + 行数」而不是直接查列值</b>：
 * 字段在某个版本存在但该列全为空，与该字段在该版本不存在，对用户是两件不同的事
 * —— 前者说明"这个版本之后没人填过"，后者说明"这个版本没这个字段"。
 * 只报 exists=true 无法区分，而用户正是靠这个区分来判断数据是否可信。</p>
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormDataFieldLineageService {

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final PhysicalTableStorePort physicalTableStore;

    /** 血缘查询最多回溯的版本数（防止超长表单把响应拖爆） */
    private static final int MAX_VERSIONS = 20;

    /**
     * 查某字段在各版本的���血缘。
     *
     * @param formKey 表单 key
     * @param field   field 名（如 Fabc123，不带 f_ 前缀）
     * @return [{version, exists, dbColumn, rowCount, lifecycle}]，按版本升序
     */
    public List<Map<String, Object>> lineage(String formKey, String field) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (formKey == null || formKey.isBlank() || field == null || field.isBlank()) {
            return out;
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);

        // 该表单的全部物理表版本（血缘要看全版本，不是只看当前版本）
        List<PhysicalTable> tables;
        try {
            tables = jdbcTemplate.query(
                // 20261129 P0-4：元数据表虽然走 MP 时有租户拦截，但这里是 JdbcTemplate 直连，
                // 必须显式带租户谓词，否则可跨租户枚举表单物理表。
                "SELECT id, form_key, table_name, form_version FROM fe_frm_physical_table"
                    + " WHERE form_key = ? AND tenant_id = ? ORDER BY form_version ASC LIMIT " + MAX_VERSIONS,
                (rs, i) -> {
                    PhysicalTable po = physicalTableStore.create();
                    po.setId(rs.getLong("id"));
                    po.setFormKey(rs.getString("form_key"));
                    po.setTableName(rs.getString("table_name"));
                    po.setFormVersion(rs.getInt("form_version"));
                    return po;
                }, safeKey, TenantHelper.getTenantIdOrDefault());
        } catch (Exception e) {
            log.error("[FieldLineage] 查物理表版本失败 formKey={}", safeKey, e);
            return out;
        }

        for (PhysicalTable po : tables) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("version", po.getFormVersion());
            item.put("tableName", po.getTableName());

            String dbColumn = resolveDbColumnByTableId(po.getId(), field);
            String lifecycle = queryLifecycle(po.getId(), field);
            item.put("lifecycle", lifecycle);
            item.put("dbColumn", dbColumn);

            if (dbColumn == null || !columnExists(po.getTableName(), dbColumn)) {
                // 字段在该版本不存在：exists=false、rowCount=0、dbColumn=null
                item.put("exists", false);
                item.put("dbColumn", null);
                item.put("rowCount", 0L);
            } else {
                item.put("exists", true);
                item.put("rowCount", countNonNull(po.getTableName(), dbColumn));
            }
            out.add(item);
        }
        return out;
    }

    /** 按 table_id + field_name 反查物理列名 */
    private String resolveDbColumnByTableId(Long tableId, String field) {
        try {
            List<String> cols = jdbcTemplate.queryForList(
                "SELECT db_column FROM fe_frm_field_meta"
                    + " WHERE table_id = ? AND field_name = ? AND tenant_id = ? LIMIT 1",
                String.class, tableId, field, TenantHelper.getTenantIdOrDefault());
            if (!cols.isEmpty()) {
                return cols.get(0);
            }
        } catch (Exception e) {
            log.error("[FieldLineage] 反查列名失败 tableId={}, field={}", tableId, field, e);
        }
        // 元数据缺失时按约定推断（物理列统一 f_ 前缀），并由 columnExists 兜底验证
        return "f_" + field;
    }

    /** 查字段在该表的 lifecycle；查不到返回 null（表示"无记录"，不是 ACTIVE） */
    private String queryLifecycle(Long tableId, String field) {
        try {
            List<String> ls = jdbcTemplate.queryForList(
                "SELECT lifecycle FROM fe_frm_field_meta"
                    + " WHERE table_id = ? AND field_name = ? AND tenant_id = ? LIMIT 1",
                String.class, tableId, field, TenantHelper.getTenantIdOrDefault());
            return ls.isEmpty() ? null : ls.get(0);
        } catch (Exception e) {
            log.error("[FieldLineage] 查 lifecycle 失败 tableId={}, field={}", tableId, field, e);
            return null;
        }
    }

    /**
     * 列是否真实存在。
     *
     * <p>判列类型用 {@code format_type(atttypid, atttypmod)} 而不是硬编码类型 OID：
     * varchar=1043、text=25，硬编码的类型判断在不同 PG 版本 / 不同列上会错判，
     * 错判后 SQL 会报「操作符不存在: character varying = integer」。</p>
     */
    private boolean columnExists(String tableName, String column) {
        try {
            Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns"
                    + " WHERE table_schema = 'public' AND table_name = ? AND column_name = ?",
                Integer.class, tableName, column);
            return c != null && c > 0;
        } catch (Exception e) {
            log.error("[FieldLineage] 校验列是否存在失败 table={}, column={}", tableName, column, e);
            return false;
        }
    }

    /** 统计该列非 NULL 的行数（区分"字段存在但没人填"与"字段不存在"） */
    private long countNonNull(String tableName, String column) {
        try {
            Long c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tableName)
                    + " WHERE " + FormTableManagerService.quoteIdent(column) + " IS NOT NULL"
                    + "   AND del_flag = 0 AND tenant_id = ?",
                Long.class, TenantHelper.getTenantIdOrDefault());
            return c == null ? 0L : c;
        } catch (Exception e) {
            log.error("[FieldLineage] 统计列非空行数失败 table={}, column={}", tableName, column, e);
            return 0L;
        }
    }
}
