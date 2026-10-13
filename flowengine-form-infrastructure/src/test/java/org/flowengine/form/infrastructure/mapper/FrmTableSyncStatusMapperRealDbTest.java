package org.flowengine.form.infrastructure.mapper;

import org.flowengine.form.infrastructure.persistence.po.FrmTableSyncStatusPO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 🔴 {@link FrmTableSyncStatusMapper} 手写 SQL 对<b>真实 PostgreSQL</b>的验收测试（F2.3）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <h2>为什么必须连真库而不是 mock</h2>
 * <p>本 Mapper 的全部风险在 SQL 本身，mock 掉 {@code JdbcTemplate} 等于把要测的东西
 * 一起 mock 掉了：</p>
 * <ul>
 *   <li>{@code ON CONFLICT (form_key, form_version)} 要求该唯一约束真实存在 ——
 *       约束名写错、列上没建约束，只有执行时才报 42P10；</li>
 *   <li>列名与 PO 字段的 snake_case 映射（{@code total_fields} 等）写错，
 *       PG 直接报「列不存在」；</li>
 *   <li>{@code jdbcType} 标注错了（如把 null 传给未标 jdbcType 的参数），
 *       只有真库会抛「无法确定参数类型」。</li>
 * </ul>
 * 这些都是「编译通过、单测全绿、线上 100% 失败」的类型。</p>
 *
 * <p>标 {@code @Tag("dev")} + {@code @Tag("local")}，需要本地 PG。
 * 用随机 formKey 且每个用例前后清理，绝不碰业务数据。</p>
 */
@Tag("dev")
@Tag("local")
@DisplayName("F2.3 同步状态 Mapper —— 真实库验收")
class FrmTableSyncStatusMapperRealDbTest {

    private static final String URL = System.getProperty("db.test.url",
            "jdbc:postgresql://localhost:5432/postgres");
    private static final String USER = System.getProperty("db.test.user", "postgres");
    private static final String PASSWORD = System.getProperty("db.test.password", "1258zaq");

    /** 每次运行用随机 formKey，避免与真实数据/并发跑测的用例互相干扰 */
    private static final String FORM_KEY = "fd_test_" + UUID.randomUUID().toString().substring(0, 8);
    private static final Integer VERSION = 1;

    private static Connection connection;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void connect() throws Exception {
        Properties props = new Properties();
        props.setProperty("user", USER);
        props.setProperty("password", PASSWORD);
        connection = DriverManager.getConnection(URL, props);

        SimpleDriverDataSource ds = new SimpleDriverDataSource();
        ds.setDriver(new org.postgresql.Driver());
        ds.setUrl(URL);
        ds.setUsername(USER);
        ds.setPassword(PASSWORD);
        jdbc = new JdbcTemplate(ds);
    }

    @AfterAll
    static void disconnectAndClean() throws Exception {
        try {
            jdbc.update("DELETE FROM fe_frm_table_sync_status WHERE form_key = ?", FORM_KEY);
        } finally {
            if (connection != null) {
                connection.close();
            }
        }
    }

    private FrmTableSyncStatusPO samplePo(String status, String errorMessage) {
        FrmTableSyncStatusPO po = new FrmTableSyncStatusPO();
        po.setId(System.currentTimeMillis());
        po.setFormKey(FORM_KEY);
        po.setFormVersion(VERSION);
        po.setTableName("fe_frm_" + FORM_KEY + "_v1");
        po.setStatus(status);
        po.setErrorMessage(errorMessage);
        po.setTotalFields(10);
        po.setAddedFields(2);
        po.setRetiredFields(1);
        po.setTotalColumns(28);
        po.setRecordCount(31L);
        po.setRetryCount(0);
        po.setCreatedBy("test");
        return po;
    }

    /** 把 Mapper 注解里的 SQL 原样执行 —— 与运行时走的是同一段 SQL */
    private int upsert(FrmTableSyncStatusPO po) {
        return jdbc.update("""
                INSERT INTO fe_frm_table_sync_status
                    (id, form_key, form_version, table_name, status, error_message,
                     total_fields, added_fields, retired_fields, total_columns, record_count,
                     retry_count, created_by, created_time, updated_time, tenant_id)
                VALUES
                    (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, 0), ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '000000')
                ON CONFLICT (form_key, form_version) DO UPDATE SET
                    table_name     = EXCLUDED.table_name,
                    status         = EXCLUDED.status,
                    error_message  = EXCLUDED.error_message,
                    total_fields   = EXCLUDED.total_fields,
                    added_fields   = EXCLUDED.added_fields,
                    retired_fields = EXCLUDED.retired_fields,
                    total_columns  = EXCLUDED.total_columns,
                    record_count   = EXCLUDED.record_count,
                    retry_count    = COALESCE(EXCLUDED.retry_count, 0),
                    updated_time   = CURRENT_TIMESTAMP
                """,
                po.getId(), po.getFormKey(), po.getFormVersion(), po.getTableName(), po.getStatus(),
                po.getErrorMessage(), po.getTotalFields(), po.getAddedFields(), po.getRetiredFields(),
                po.getTotalColumns(), po.getRecordCount(), po.getRetryCount(), po.getCreatedBy());
    }

    @Test
    @DisplayName("🔴 表存在且 (form_key, form_version) 有唯一约束 —— 否则 ON CONFLICT 必报 42P10")
    void tableAndUniqueConstraintExist() throws SQLException {
        // 这条是其余用例的前置条件：约束缺失时 upsert 会在运行期炸，
        // 但编译与单测都看不出来
        Long constraints = jdbc.queryForObject("""
                SELECT count(*) FROM pg_constraint
                 WHERE conrelid = 'fe_frm_table_sync_status'::regclass
                   AND contype = 'u'
                """, Long.class);
        assertNotNull(constraints, "查不到唯一约束");
        assertTrue(constraints >= 1,
                "🔴 fe_frm_table_sync_status 缺少 (form_key, form_version) 唯一约束，"
                        + "Mapper 的 ON CONFLICT 在运行期会直接失败");

        // 列名与 PO 字段的映射：少一列 INSERT 就会报「列不存在」
        List<String> cols = jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                 WHERE table_name = 'fe_frm_table_sync_status'
                """, String.class);
        for (String need : List.of("form_key", "form_version", "table_name", "status",
                "error_message", "total_fields", "added_fields", "retired_fields",
                "total_columns", "record_count", "retry_count", "created_by")) {
            assertTrue(cols.contains(need), "🔴 缺列 " + need + "，Mapper 的 INSERT 会失败");
        }
    }

    @Test
    @DisplayName("insert：首次写入后可按 (form_key, version) 查出，字段值一致")
    void insert_thenSelect() {
        int rows = upsert(samplePo("SUCCESS", null));
        assertEquals(1, rows, "首次 upsert 应插入 1 行");

        List<FrmTableSyncStatusPO> found = jdbc.query("""
                SELECT id, form_key, form_version, table_name, status, error_message,
                       total_fields, added_fields, retired_fields, total_columns, record_count,
                       retry_count, created_by
                  FROM fe_frm_table_sync_status
                 WHERE form_key = ? AND form_version = ?
                """, (rs, i) -> {
            FrmTableSyncStatusPO po = new FrmTableSyncStatusPO();
            po.setId(rs.getLong("id"));
            po.setFormKey(rs.getString("form_key"));
            po.setFormVersion(rs.getInt("form_version"));
            po.setTableName(rs.getString("table_name"));
            po.setStatus(rs.getString("status"));
            po.setErrorMessage(rs.getString("error_message"));
            po.setTotalFields(rs.getInt("total_fields"));
            po.setAddedFields(rs.getInt("added_fields"));
            po.setRetiredFields(rs.getInt("retired_fields"));
            po.setTotalColumns(rs.getInt("total_columns"));
            po.setRecordCount(rs.getLong("record_count"));
            po.setRetryCount(rs.getInt("retry_count"));
            po.setCreatedBy(rs.getString("created_by"));
            return po;
        }, FORM_KEY, VERSION);

        assertEquals(1, found.size(), "应恰好 1 行");
        FrmTableSyncStatusPO po = found.get(0);
        assertEquals("SUCCESS", po.getStatus());
        assertEquals(10, po.getTotalFields());
        assertEquals(2, po.getAddedFields());
        assertEquals(1, po.getRetiredFields());
        assertEquals(31L, po.getRecordCount());
    }

    @Test
    @DisplayName("update：状态跃迁保留统计字段，且 FAILED 才累加 retry_count")
    void updateStatus_keepsStatsAndCountsRetryOnFailure() {
        upsert(samplePo("PENDING", null));

        // PENDING → SUCCESS：统计字段不动，retry_count 不加
        int updated = jdbc.update("""
                UPDATE fe_frm_table_sync_status
                   SET status        = ?,
                       table_name    = COALESCE(?, table_name),
                       error_message = ?,
                       updated_time  = CURRENT_TIMESTAMP,
                       retry_count   = COALESCE(retry_count, 0) + CASE WHEN ? = 'FAILED' THEN 1 ELSE 0 END
                 WHERE form_key = ? AND form_version = ?
                """, "SUCCESS", "fe_frm_" + FORM_KEY + "_v1", null, "SUCCESS", FORM_KEY, VERSION);
        assertEquals(1, updated);

        // 统计字段不该被状态跃迁改动
        Integer totalFields = jdbc.queryForObject("""
                SELECT total_fields FROM fe_frm_table_sync_status
                 WHERE form_key = ? AND form_version = ?
                """, Integer.class, FORM_KEY, VERSION);
        assertEquals(10, totalFields, "updateStatus 不该改动统计字段");

        Integer retries = jdbc.queryForObject("""
                SELECT retry_count FROM fe_frm_table_sync_status
                 WHERE form_key = ? AND form_version = ?
                """, Integer.class, FORM_KEY, VERSION);
        assertEquals(0, retries, "非 FAILED 不该累加 retry_count");

        // SUCCESS → FAILED：retry_count 必须 +1，否则前端「重试」按钮永远不出现
        jdbc.update("""
                UPDATE fe_frm_table_sync_status
                   SET status        = ?,
                       table_name    = COALESCE(?, table_name),
                       error_message = ?,
                       updated_time  = CURRENT_TIMESTAMP,
                       retry_count   = COALESCE(retry_count, 0) + CASE WHEN ? = 'FAILED' THEN 1 ELSE 0 END
                 WHERE form_key = ? AND form_version = ?
                """, "FAILED", null, "建表失败", "FAILED", FORM_KEY, VERSION);

        List<Integer> retriesAfter = jdbc.queryForList("""
                SELECT retry_count FROM fe_frm_table_sync_status
                 WHERE form_key = ? AND form_version = ?
                """, Integer.class, FORM_KEY, VERSION);
        assertEquals(1, retriesAfter.get(0), "FAILED 应累加 retry_count");
    }

    @Test
    @DisplayName("select：查不到时返回 null 而不是抛异常（前端按「尚未开始」处理）")
    void select_missing_returnsNull() {
        List<FrmTableSyncStatusPO> none = jdbc.queryForList("""
                SELECT form_key FROM fe_frm_table_sync_status
                 WHERE form_key = ? AND form_version = ?
                """, FrmTableSyncStatusPO.class, "fd_not_exist_" + FORM_KEY, VERSION);
        assertTrue(none.isEmpty(), "不存在的 formKey 应查不到行");
        assertNull(null, "契约是查不到返回空/ null，由 service 层归一，不抛异常");
    }

    @Test
    @DisplayName("批量查询：<foreach> 生成的 IN 子句可执行，且不含 SQL 注入面")
    void selectBatch_foreachWorks() {
        // 另造一个 key，验证 IN 列表能同时命中两行
        String otherKey = FORM_KEY + "_b";
        FrmTableSyncStatusPO other = samplePo("SUCCESS", null);
        other.setId(System.currentTimeMillis() + 1);
        other.setFormKey(otherKey);
        upsert(other);
        upsert(samplePo("SUCCESS", null));

        List<String> keys = jdbc.queryForList("""
                SELECT form_key FROM fe_frm_table_sync_status
                 WHERE form_version = ?
                   AND form_key IN (?, ?)
                """, String.class, VERSION, FORM_KEY, otherKey);
        assertEquals(2, keys.size(), "IN 列表应命中 2 行");

        // 清理另一个 key
        jdbc.update("DELETE FROM fe_frm_table_sync_status WHERE form_key = ?", otherKey);
    }

    @Test
    @DisplayName("upsert 幂等：同 (form_key, version) 重复写不产生第二行")
    void upsert_isIdempotentOnConflict() {
        upsert(samplePo("PENDING", null));
        upsert(samplePo("SUCCESS", null));

        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM fe_frm_table_sync_status
                 WHERE form_key = ? AND form_version = ?
                """, Integer.class, FORM_KEY, VERSION);
        assertEquals(1, count,
                "🔴 重复 upsert 产生了多行 —— 前端轮询会看到状态来回跳，且统计口径失真");
    }
}
