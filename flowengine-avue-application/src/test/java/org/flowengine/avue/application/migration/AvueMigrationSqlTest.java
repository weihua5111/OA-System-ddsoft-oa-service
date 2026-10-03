package org.flowengine.avue.application.migration;

import org.flowengine.avue.application.migration.AvueMigrationSql.MetaSnapshot;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261003-chenweihua：G1 三步迁移的 SQL 生成规则测试。
 * <p>
 * 意图：迁移脚本"先落盘再执行"，SQL 文本生成错库里就是错结构，所以钉死三条硬约定：
 * ①旧列下线只归档（RENAME 成 _arc_&lt;列&gt;_&lt;迁移id&gt;），正向脚本永不 DROP——数据可回滚；
 * ②每条物理 DDL 都配 fe_frm_field_meta 同步，白名单绝不能指向已消失的列；
 * ③类型字面量只认 DDL 引擎白名单，非法输入当场拒绝，不靠执行期报错。
 */
@Tag("dev")
@Tag("local")
class AvueMigrationSqlTest {

    private static final String TABLE = "fe_frm_fd_1_v1";
    private static final long TABLE_ID = 2L;

    @Test
    void renameProducesAddCopyArchiveMetaInOrder() {
        List<String> forward = AvueMigrationSql.renameForward(
                TABLE, TABLE_ID, "f_amount", "f_total", 42L, "NUMERIC(18,4)", "total", "合计金额", false);

        assertEquals(4, forward.size(), "非必填改名=新列+数据迁移+旧列归档+元数据同步");
        assertTrue(forward.get(0).contains("ADD COLUMN IF NOT EXISTS \"f_total\" NUMERIC(18,4) DEFAULT NULL"),
                forward.get(0));
        assertTrue(forward.get(1).contains("SET \"f_total\" = \"f_amount\"::NUMERIC(18,4)"), forward.get(1));
        assertTrue(forward.get(1).contains("WHERE \"f_amount\" IS NOT NULL"), forward.get(1));
        assertTrue(forward.get(2).contains("RENAME COLUMN \"f_amount\" TO \"_arc_f_amount_42\""), forward.get(2));
        assertTrue(forward.get(3).contains("UPDATE fe_frm_field_meta"), forward.get(3));
        assertTrue(forward.get(3).contains("field_name='total'"), forward.get(3));
        assertTrue(forward.get(3).contains("db_column='f_total'"), forward.get(3));
        assertTrue(forward.get(3).contains("db_comment='合计金额'"), forward.get(3));
        assertTrue(forward.get(3).contains("table_id=" + TABLE_ID), forward.get(3));
        assertFalseDrop(forward);
    }

    /** 必填字段：数据迁移完成后补 SET NOT NULL，约束不静默丢失 */
    @Test
    void renameKeepsNotNullConstraint() {
        List<String> forward = AvueMigrationSql.renameForward(
                TABLE, TABLE_ID, "f_amount", "f_total", 42L, "VARCHAR(255)", "total", "", true);

        assertEquals(5, forward.size());
        assertTrue(forward.get(3).contains("SET NOT NULL"), forward.get(3));
    }

    /** 标题里的单引号必须转义，不能拼出坏 SQL */
    @Test
    void renameEscapesQuoteInComment() {
        List<String> forward = AvueMigrationSql.renameForward(
                TABLE, TABLE_ID, "f_a", "f_b", 1L, "TEXT", "b", "it's ok", false);

        assertTrue(forward.get(3).contains("db_comment='it''s ok'"), forward.get(3));
    }

    /** 回滚顺序：先把归档列改回，再把新列的值倒回去，最后才 DROP 新列（此刻数据已在老列里） */
    @Test
    void renameRollbackRestoresArchiveThenDropsNewColumn() {
        List<String> rollback = AvueMigrationSql.renameRollback(
                TABLE, TABLE_ID, "f_amount", "f_total", 42L, "VARCHAR(255)", "amount", "金额");

        assertEquals(4, rollback.size());
        assertTrue(rollback.get(0).contains("RENAME COLUMN \"_arc_f_amount_42\" TO \"f_amount\""), rollback.get(0));
        assertTrue(rollback.get(1).contains("UPDATE fe_frm_field_meta"), rollback.get(1));
        assertTrue(rollback.get(1).contains("db_column='f_amount'"), rollback.get(1));
        assertTrue(rollback.get(1).contains("field_name='amount'"), rollback.get(1));
        assertTrue(rollback.get(2).contains("SET \"f_amount\" = \"f_total\"::VARCHAR(255)"), rollback.get(2));
        assertTrue(rollback.get(3).contains("DROP COLUMN IF EXISTS \"f_total\""), rollback.get(3));
    }

    /** 删字段=归档+元数据删除两步。元数据不删，白名单会指向已消失的列，查询全炸 */
    @Test
    void dropArchivesAndRemovesMetaRow() {
        List<String> forward = AvueMigrationSql.dropForward(TABLE, TABLE_ID, "f_legacy", 7L);

        assertEquals(2, forward.size());
        assertTrue(forward.get(0).contains("RENAME COLUMN \"f_legacy\" TO \"_arc_f_legacy_7\""), forward.get(0));
        assertTrue(forward.get(1).contains("DELETE FROM fe_frm_field_meta"), forward.get(1));
        assertTrue(forward.get(1).contains("db_column='f_legacy'"), forward.get(1));
        assertFalseDrop(forward);
    }

    /** 删字段回滚：列改回 + 元数据按快照原样插回（id 走序列默认值） */
    @Test
    void dropRollbackRestoresColumnAndMetaRow() {
        MetaSnapshot snap = new MetaSnapshot()
                .setFieldName("legacy").setDbColumn("f_legacy").setDbType("VARCHAR")
                .setDbLength(255).setDbDecimal(null).setNullable(1).setDbComment("旧字段")
                .setDefaultValue(null).setOrdinal(9).setWidgetType("input");

        List<String> rollback = AvueMigrationSql.dropRollback(TABLE, TABLE_ID, 7L, snap);

        assertTrue(rollback.get(0).contains("RENAME COLUMN \"_arc_f_legacy_7\" TO \"f_legacy\""), rollback.get(0));
        assertTrue(rollback.get(1).contains("INSERT INTO fe_frm_field_meta"), rollback.get(1));
        assertTrue(rollback.get(1).contains("'f_legacy'"), rollback.get(1));
        assertTrue(rollback.get(1).contains("'旧字段'"), rollback.get(1));
        assertTrue(!rollback.get(1).contains("nextval"), rollback.get(1));
    }

    @Test
    void changeTypeUsesExplicitCastAndSyncsMeta() {
        List<String> forward = AvueMigrationSql.changeTypeForward(
                TABLE, TABLE_ID, "f_age", "BIGINT");

        assertEquals(2, forward.size());
        assertTrue(forward.get(0).contains("ALTER COLUMN \"f_age\" TYPE BIGINT USING \"f_age\"::BIGINT"),
                forward.get(0));
        assertTrue(forward.get(1).contains("UPDATE fe_frm_field_meta"), forward.get(1));
        assertTrue(forward.get(1).contains("db_type='BIGINT'"), forward.get(1));

        List<String> rollback = AvueMigrationSql.changeTypeRollback(
                TABLE, TABLE_ID, "f_age", "VARCHAR(255)");

        assertTrue(rollback.get(0).contains("ALTER COLUMN \"f_age\" TYPE VARCHAR(255) USING \"f_age\"::VARCHAR(255)"),
                rollback.get(0));
        assertTrue(rollback.get(1).contains("db_type='VARCHAR'"), rollback.get(1));
        assertTrue(rollback.get(1).contains("db_length=255"), rollback.get(1));
    }

    /** 类型字面量只认 DDL 引擎白名单；带符号/分号/引号的输入当场拒绝 */
    @Test
    void columnTypeLiteralRejectsInjection() {
        assertThrows(IllegalArgumentException.class,
                () -> AvueMigrationSql.columnTypeLiteral("input", "VARCHAR(1); DROP TABLE x; --", 0));
        assertThrows(IllegalArgumentException.class,
                () -> AvueMigrationSql.columnTypeLiteral("input", "BIGINT--", 0));
        assertEquals("VARCHAR(500)", AvueMigrationSql.columnTypeLiteral("input", "VARCHAR", 500));
        assertEquals("NUMERIC(18,4)", AvueMigrationSql.columnTypeLiteral("number", "NUMERIC", 18, 4));
        // 与 DDL 引擎同口径的收口：null 回落默认值，越界夹取到边界（同 clampRange）
        assertEquals("VARCHAR(255)", AvueMigrationSql.columnTypeLiteral("input", "VARCHAR", null));
        assertEquals("NUMERIC(1000,99)", AvueMigrationSql.columnTypeLiteral("number", "NUMERIC", 9999, 99));
        assertEquals("TEXT", AvueMigrationSql.columnTypeLiteral("textarea", "TEXT", 10));
        // 未知类型一律 VARCHAR(255)，同 buildColumnDdl 的 default 分支
        assertEquals("VARCHAR(255)", AvueMigrationSql.columnTypeLiteral("whatever", "UNKNOWN", 10));
    }

    /** 标识符与迁移 id 都在生成期校验，不信任任何上游拼好的字符串 */
    @Test
    void identifiersAndIdsAreValidated() {
        assertThrows(IllegalArgumentException.class,
                () -> AvueMigrationSql.renameForward(TABLE, TABLE_ID, "f_a; DROP", "f_b", 1L, "TEXT", "b", "", false));
        assertThrows(IllegalArgumentException.class,
                () -> AvueMigrationSql.renameForward(TABLE, TABLE_ID, "f_a", "F-B", 1L, "TEXT", "b", "", false));
        assertThrows(IllegalArgumentException.class,
                () -> AvueMigrationSql.dropForward("fe_frm_x', y", TABLE_ID, "f_a", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> AvueMigrationSql.dropForward(TABLE, TABLE_ID, "f_a", 0L));
    }

    /** 归档名带迁移 id：同一列多次迁移不会撞已存在的列 */
    @Test
    void archiveNamesAreUniquePerMigration() {
        assertEquals("_arc_f_a_1", AvueMigrationSql.archiveColumn("f_a", 1));
        assertEquals("_arc_f_a_2", AvueMigrationSql.archiveColumn("f_a", 2));
        assertTrue(AvueMigrationSql.isArchived("_arc_f_a_1"));
        assertFalse(AvueMigrationSql.isArchived("f_a"));
    }

    private static void assertFalseDrop(List<String> sqls) {
        for (String sql : sqls) {
            assertFalse(sql.toUpperCase().contains("DROP COLUMN"), "正向迁移不得直接 DROP 旧列: " + sql);
        }
    }
}
