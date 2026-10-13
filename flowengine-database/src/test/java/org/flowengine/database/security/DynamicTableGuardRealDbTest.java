package org.flowengine.database.security;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 🔴 {@link DynamicTableGuard} 对<b>真实 PostgreSQL 元数据</b>的验收测试（F2.5 双向验收）。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <h2>为什么必须有这个测试</h2>
 * <p>{@code DynamicTableGuardTest} 用的是硬编码表名清单，只能证明
 * 「代码对清单的判断符合预期」。但真正要回答的问题是：
 * <b>清单和数据库里的真实情况是否一致？</b></p>
 *
 * <p>如果有人新增了一张元数据表却忘了补进 {@code METADATA_TABLES}，
 * 纯单元测试<b>永远发现不了</b>（因为它的输入就是那份清单，自证正确），
 * 而线上表现是「那张元数据表被当成数据表锁死，管理员改不了」。
 * 这个测试直接查 {@code information_schema.tables}，把清单与现实对齐。</p>
 *
 * <h2>🔴 fail-closed 而非静默跳过</h2>
 * <p>连不上库时本测试<b>直接失败</b>，不 skip。静默跳过的测试最危险：
 * 它在报告里显示为「通过」，让人以为验证过了。
 * 需要在无库环境跑单测时，请用 {@code -Dtest=...} 精确指定其它测试类。</p>
 *
 * <p>标 {@code @Tag("dev")} + {@code @Tag("local")}：需要真实 PG 连接，
 * 与 {@code AvueMigrationSqlTest} 同一约定。</p>
 */
@Tag("dev")
@Tag("local")
@DisplayName("F2.5 动态表单表保护 —— 真实 PG 元数据双向验收")
class DynamicTableGuardRealDbTest {

    private static final String URL = System.getProperty("db.test.url",
            "jdbc:postgresql://localhost:5432/postgres");
    private static final String USER = System.getProperty("db.test.user", "postgres");
    private static final String PASSWORD = System.getProperty("db.test.password", "1258zaq");

    private static Connection connection;

    private final DynamicTableGuard guard = new DynamicTableGuard();

    @BeforeAll
    static void connect() throws Exception {
        Properties props = new Properties();
        props.setProperty("user", USER);
        props.setProperty("password", PASSWORD);
        connection = DriverManager.getConnection(URL, props);
    }

    @AfterAll
    static void disconnect() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("🔴 逐表打印判定结果（验收证据）")
    void printPerTableVerdict() throws Exception {
        DynamicTableGuard realGuard = new DynamicTableGuard();
        List<String> frmTables = queryFrmTables();

        System.out.println("=== F2.5 BIDIRECTIONAL ACCEPTANCE (real PG + real guard) ===");
        System.out.println("fe_frm_* tables found in public schema: " + frmTables.size());

        int blocked = 0;
        int allowed = 0;
        for (String t : frmTables) {
            boolean isProtectedTable = realGuard.isProtectedDynamicTable(t);
            // 走 SQL 工作台的真实拦截路径（不是直接调 assert）
            boolean ddlBlocked = !realGuard.findDdlViolations(
                    "ALTER TABLE " + t + " DROP COLUMN f_title").isEmpty();
            boolean dmlAllowed = realGuard.findDdlViolations("SELECT * FROM " + t).isEmpty();

            String verdict;
            if (isProtectedTable && ddlBlocked) {
                verdict = "BLOCKED(ok)";
                blocked++;
            } else if (!isProtectedTable && !ddlBlocked) {
                verdict = "ALLOWED(ok)";
                allowed++;
            } else {
                verdict = "*** WRONG ***";
            }
            System.out.printf("  %-28s %-14s ddl=%-9s dml=%-9s%n",
                    t, verdict,
                    ddlBlocked ? "BLOCKED" : "ALLOWED",
                    dmlAllowed ? "ALLOWED" : "BLOCKED");
        }
        System.out.println("  dynamic data tables blocked = " + blocked);
        System.out.println("  metadata tables allowed    = " + allowed);
        System.out.println("  expected: 6 blocked / 7 allowed");
        System.out.println("  RESULT: " + ((blocked == 6 && allowed == 7) ? "PASS" : "FAIL"));
        System.out.println("=========================================================");
    }

    // ==================== 验收 ①：动态数据表 DDL 必须被拒 ====================

    @Test
    @DisplayName("🔴 验收①：对真实动态数据表执行 DDL 的 SQL 被判定为违规")
    void realDynamicTables_ddlRejected() throws Exception {
        List<String> dynamicTables = queryFrmTables();
        List<String> dataTables = dynamicTables.stream()
                .filter(t -> !DynamicTableGuard.METADATA_TABLES.contains(t))
                .toList();

        assertFalse(dataTables.isEmpty(),
                "🔴 库里没有找到任何动态数据表，测试前提不成立（清单可能已与现实脱节）");

        for (String table : dataTables) {
            // 走 SQL 工作台的拦截路径（而不是直接调 assert），这才是真实入口
            List<String> violations = guard.findDdlViolations("ALTER TABLE " + table + " DROP COLUMN f_title");
            assertFalse(violations.isEmpty(),
                    "🔴 真实动态表 " + table + " 的 DDL 未被拦截 —— 保护失效");

            assertTrue(guard.isProtectedDynamicTable(table),
                    "🔴 " + table + " 未被识别为受保护的动态表");
        }
    }

    // ==================== 验收 ②：元数据表 DDL 必须被放行 ====================

    @Test
    @DisplayName("🔴 验收②：对真实元数据表执行 DDL 被放行（防「一刀切」锁死元数据管理）")
    void realMetadataTables_ddlAllowed() throws Exception {
        List<String> frmTables = queryFrmTables();
        List<String> metaTables = frmTables.stream()
                .filter(t -> DynamicTableGuard.METADATA_TABLES.contains(t))
                .toList();

        assertFalse(metaTables.isEmpty(), "库里没有找到任何 fe_frm_ 元数据表，测试前提不成立");

        for (String table : metaTables) {
            assertFalse(guard.isProtectedDynamicTable(table),
                    "🔴 " + table + " 是元数据表却被判定为受保护 —— 这是一刀切，7 张元数据表会被锁死");
            assertTrue(guard.findDdlViolations("ALTER TABLE " + table + " DROP COLUMN dummy_col").isEmpty(),
                    "🔴 元数据表 " + table + " 的 DDL 被误拦，元数据管理能力被破坏");
            assertTrue(guard.findDdlViolations("CREATE INDEX idx_probe ON " + table + " (id)").isEmpty(),
                    "🔴 元数据表 " + table + " 的建索引被误拦");
        }
    }

    // ==================== 验收 ③：清单与真实库一致 ====================

    @Test
    @DisplayName("🔴 验收③：放行清单与库里真实的 fe_frm_ 表双向对齐（不多不少）")
    void metadataListMatchesRealDatabase() throws Exception {
        Set<String> realFrmTables = new LinkedHashSet<>(queryFrmTables());
        Set<String> whitelist = DynamicTableGuard.METADATA_TABLES;

        // ① 清单里有的表，库里必须真实存在（防止清单里写了已删除的表）
        for (String listed : whitelist) {
            assertTrue(realFrmTables.contains(listed),
                    "🔴 放行清单里的 " + listed + " 在数据库中不存在，"
                            + "请确认是否已被删除并同步清理清单");
        }

        // ② 库里每张非数据表（即元数据表）都必须在清单里
        //    漏登记的后果：那张表被当成动态数据表锁死，管理员无法维护
        List<String> unlisted = realFrmTables.stream()
                .filter(t -> !guard.isDynamicDataTableShape(t))
                .filter(t -> !whitelist.contains(t))
                .toList();
        assertTrue(unlisted.isEmpty(),
                "🔴 库中存在未被登记的 fe_frm_ 表：" + unlisted
                        + "。它们会被当成动态数据表而锁死，请补进 DynamicTableGuard.METADATA_TABLES");
    }

    // ==================== 验收 ④：真实类型名能被正确归一化 ====================

    @Test
    @DisplayName("🔴 验收④：真实 PG 类型名能被类型矩阵正确归一")
    void realColumnTypes_normalizeCorrectly() throws Exception {
        // 实测 fe_frm_fd_1_v1 的列类型是 character varying(64)，
        // 而前端/表单引擎给的是 VARCHAR(64)。两者必须归一为同一个键，
        // 否则 varchar 长度检查会失效。
        List<String> rawTypes = queryColumnTypes("fe_frm_fd_1_v1");
        assertFalse(rawTypes.isEmpty(), "未能读到 fe_frm_fd_1_v1 的列类型");

        for (String raw : rawTypes) {
            String normalized = ColumnTypeChangeMatrix.normalizeType(raw);
            assertFalse(normalized.isBlank(), "类型归一化结果为空: " + raw);
            // 归一化必须是幂等的：normalize(normalize(x)) == normalize(x)
            assertEquals(normalized, ColumnTypeChangeMatrix.normalizeType(normalized),
                    "🔴 类型归一化不幂等: " + raw + " → " + normalized);
        }

        // 专门验证 information_schema 的写法与前端短写法归一到同一个键
        assertEquals(ColumnTypeChangeMatrix.normalizeType("character varying(64)"),
                ColumnTypeChangeMatrix.normalizeType("VARCHAR(64)"),
                "🔴 information_schema 写法与前端短写法未归一，长度比较会失效");
    }

    @Test
    @DisplayName("🔴 验收⑤：真实动态表的 DML 被放行（保护不能妨碍正常业务）")
    void realDynamicTables_dmlAllowed() throws Exception {
        List<String> dataTables = queryFrmTables().stream()
                .filter(t -> !DynamicTableGuard.METADATA_TABLES.contains(t))
                .toList();
        for (String table : dataTables) {
            assertTrue(guard.findDdlViolations("SELECT * FROM " + table).isEmpty(),
                    "🔴 读取动态表数据被误拦: " + table);
            assertTrue(guard.findDdlViolations(
                    "UPDATE " + table + " SET id = id WHERE id IS NOT NULL").isEmpty(),
                    "🔴 更新动态表数据被误拦: " + table);
            assertTrue(guard.findDdlViolations(
                    "DELETE FROM " + table + " WHERE id = -1").isEmpty(),
                    "🔴 删除动态表数据被误拦: " + table);
        }
    }

    // ==================== 查询辅助 ====================

    /** 查库里所有 fe_frm_ 开头的表（与实查口径一致） */
    private List<String> queryFrmTables() throws Exception {
        List<String> result = new ArrayList<>();
        String sql = "SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name LIKE 'fe_frm%' "
                + "AND table_type = 'BASE TABLE' ORDER BY table_name";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(rs.getString(1));
            }
        }
        return result;
    }

    /** 用 format_type 取列类型（与生产代码同源） */
    private List<String> queryColumnTypes(String table) throws Exception {
        List<String> result = new ArrayList<>();
        String sql = "SELECT format_type(a.atttypid, a.atttypmod) "
                + "FROM pg_attribute a JOIN pg_class c ON c.oid = a.attrelid "
                + "JOIN pg_namespace n ON n.oid = c.relnamespace "
                + "WHERE n.nspname = 'public' AND c.relname = ? "
                + "AND a.attnum > 0 AND NOT a.attisdropped";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, table);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rs.getString(1));
                }
            }
        }
        return result;
    }
}