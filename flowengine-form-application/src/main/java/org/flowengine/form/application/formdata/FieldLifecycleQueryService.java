package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.application.formdata.dto.RetiredFieldVO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 20261013-chenweihua: 字段生命周期查询服务（清单 B1 / F1.5）
 *
 * <p>只读服务，不做任何写操作。职责是把 {@code fe_frm_field_meta.lifecycle}
 * 这一列变成用户能看懂的接口：</p>
 * <ul>
 *   <li>{@link #listFields} —— 某版本全部字段（含 lifecycle）</li>
 *   <li>{@link #listRetiredFields} —— 跨版本全部退役字段（供 B5 同名字段关联用）</li>
 * </ul>
 *
 * <p><b>为什么用 JdbcTemplate 直查而不是 MP</b>：这两个查询都要
 * {@code fe_frm_field_meta JOIN fe_frm_physical_table} 才能拿到 formKey/version
 * （前者表里只有 table_id，没有 form_key），MP 的 QueryWrapper 表达多表连接很别扭。
 * 且 recordCount 需要按物理表逐个 count，那是动态 SQL，只能手写。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FieldLifecycleQueryService {

    private final JdbcTemplate jdbcTemplate;

    /** ISO 8601，与前端约定的 createTime 格式一致 */
    private static final DateTimeFormatter ISO8601 = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /**
     * 20261013-chenweihua: 查该版本全部字段元数据（含 lifecycle）
     *
     * @param formKey      表单 key
     * @param formVersion  版本
     * @return 字段列表（按 ordinal 升序）；无数据返回空列表，<b>不返回 null</b>
     */
    public List<RetiredFieldVO> listFields(String formKey, Integer formVersion) {
        List<RetiredFieldVO> result = new ArrayList<>();
        if (formKey == null || formKey.isBlank() || formVersion == null) {
            return result;
        }
        String sql =
            "SELECT fm.field_name, fm.db_column, fm.db_type, fm.db_comment, " +
            "       fm.lifecycle, fm.created_time, pt.form_key, pt.form_version, pt.table_name " +
            "  FROM fe_frm_field_meta fm " +
            "  JOIN fe_frm_physical_table pt ON pt.id = fm.table_id " +
            " WHERE pt.form_key = ? AND pt.form_version = ? " +
            " ORDER BY fm.ordinal ASC";
        try {
            jdbcTemplate.query(sql, rs -> {
                RetiredFieldVO vo = new RetiredFieldVO();
                vo.setFormKey(rs.getString("form_key"));
                vo.setFormVersion(rs.getInt("form_version"));
                vo.setFieldName(rs.getString("field_name"));
                vo.setTitle(rs.getString("db_comment"));
                vo.setDbColumn(rs.getString("db_column"));
                vo.setDbType(rs.getString("db_type"));
                vo.setLifecycle(rs.getString("lifecycle"));
                java.sql.Timestamp ts = rs.getTimestamp("created_time");
                vo.setCreateTime(ts == null ? null : ISO8601.format(ts.toLocalDateTime()));
                // recordCount 只对退役字段有意义（活跃字段用户不关心有多少行）
                vo.setRecordCount("RETIRED".equals(rs.getString("lifecycle"))
                    ? countNonNullRows(rs.getString("table_name"), rs.getString("db_column"))
                    : null);
                result.add(vo);
            }, FormTableManagerService.sanitizeFormKeyStatic(formKey), formVersion);
        } catch (Exception e) {
            log.error("[FieldLifecycleQuery] 查询字段元数据失败 formKey={}, version={}: {}",
                formKey, formVersion, e.getMessage());
            return result;
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 跨版本查全部退役字段（供「同名字段关联」对话框用）
     *
     * @param formKey 表单 key
     * @return 该表单所有版本的退役字段，按版本倒序；无数据返回空列表，<b>不返回 null</b>
     */
    public List<RetiredFieldVO> listRetiredFields(String formKey) {
        List<RetiredFieldVO> result = new ArrayList<>();
        if (formKey == null || formKey.isBlank()) {
            return result;
        }
        String sql =
            "SELECT fm.field_name, fm.db_column, fm.db_type, fm.db_comment, " +
            "       fm.lifecycle, fm.created_time, pt.form_key, pt.form_version, pt.table_name " +
            "  FROM fe_frm_field_meta fm " +
            "  JOIN fe_frm_physical_table pt ON pt.id = fm.table_id " +
            " WHERE pt.form_key = ? AND fm.lifecycle = 'RETIRED' " +
            " ORDER BY pt.form_version DESC, fm.ordinal ASC";
        try {
            jdbcTemplate.query(sql, rs -> {
                RetiredFieldVO vo = new RetiredFieldVO();
                vo.setFormKey(rs.getString("form_key"));
                vo.setFormVersion(rs.getInt("form_version"));
                vo.setFieldName(rs.getString("field_name"));
                vo.setTitle(rs.getString("db_comment"));
                vo.setDbColumn(rs.getString("db_column"));
                vo.setDbType(rs.getString("db_type"));
                vo.setLifecycle(rs.getString("lifecycle"));
                java.sql.Timestamp ts = rs.getTimestamp("created_time");
                vo.setCreateTime(ts == null ? null : ISO8601.format(ts.toLocalDateTime()));
                vo.setRecordCount(countNonNullRows(rs.getString("table_name"), rs.getString("db_column")));
                result.add(vo);
            }, FormTableManagerService.sanitizeFormKeyStatic(formKey));
        } catch (Exception e) {
            log.error("[FieldLifecycleQuery] 查询退役字段失败 formKey={}: {}", formKey, e.getMessage());
            return result;
        }
        return result;
    }

    /**
     * 20261013-chenweihua: 统计某物理列的非空行数
     *
     * <p>用 COUNT(*) FILTER 一次算出「非空行数」而不是 COUNT(列) 两次查询。
     * 两种写法在 PG 下性能相同，但 FILTER 只需扫一遍表，
     * 且语义直白 —— 用户看的是「这个字段还有多少数据」，不是「表有多少行」。</p>
     *
     * <p>表名/列名必须走 quoteIdent：它们来自元数据表而非用户输入，
     * 但元数据表的写入方是外部导入路径，不能假设它一定干净。
     * 这里出问题应该是 500 而不是 SQL 注入。</p>
     */
    private Integer countNonNullRows(String tableName, String dbColumn) {
        if (tableName == null || dbColumn == null) {
            return 0;
        }
        try {
            Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FILTER (WHERE " + FormTableManagerService.quoteIdent(dbColumn) + " IS NOT NULL) "
                    + "FROM " + FormTableManagerService.quoteIdent(tableName)
                    + " WHERE tenant_id = ?",
                Integer.class, TenantHelper.getTenantIdOrDefault());
            return cnt == null ? 0 : cnt;
        } catch (Exception e) {
            // 表被归档/删除/列不存在都不该让整个列表接口失败
            log.debug("[FieldLifecycleQuery] 统计非空行数失败 table={}, col={}: {}",
                tableName, dbColumn, e.getMessage());
            return 0;
        }
    }
}
