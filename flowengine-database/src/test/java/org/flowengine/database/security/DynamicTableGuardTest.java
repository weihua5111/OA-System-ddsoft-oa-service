package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 🔴 {@link DynamicTableGuard} 契约测试 —— 本批次最重要的安全约束。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>测试设计的核心原则：必须双向验证。</b>
 * 只测「动态数据表被拒」是不够的 —— 如果实现是 {@code startsWith("fe_frm_")} 一刀切，
 * 这类测试会<b>全部通过</b>，而 7 张元数据表已被误锁死。
 * 所以每一类操作都必须成对地测「动态表拒绝」+「元数据表放行」。</p>
 *
 * <p>所有用例使用<b>真实表名</b>（20261013 实查 {@code information_schema.tables} 得到）：
 * 数据表 {@code fe_frm_fd_1_v1}…{@code fe_frm_fd_6_v1}，
 * 元数据表 {@code fe_frm_physical_table} 等 7 张。</p>
 */
@Tag("dev")
class DynamicTableGuardTest {

    private final DynamicTableGuard guard = new DynamicTableGuard();

    /** 实查得到的 7 张元数据表 —— 任何一张被误锁死都是权限事故 */
    private static final List<String> REAL_METADATA_TABLES = List.of(
            "fe_frm_physical_table",
            "fe_frm_field_meta",
            "fe_frm_table_sync_status",
            "fe_frm_ddl_log",
            "fe_frm_field_rename_map",
            "fe_frm_sub_table",
            "fe_frm_migration_log");

    /** 实查得到的 6 张动态数据表 */
    private static final List<String> REAL_DYNAMIC_TABLES = List.of(
            "fe_frm_fd_1_v1", "fe_frm_fd_2_v1", "fe_frm_fd_3_v1",
            "fe_frm_fd_4_v1", "fe_frm_fd_5_v1", "fe_frm_fd_6_v1");

    // ==================== 第一层：表名判定 ====================

    @Nested
    @DisplayName("① 动态数据表判定 —— 必须识别为受保护")
    class DynamicTableDetection {

        @ParameterizedTest(name = "{0} 是受保护的动态表")
        @ValueSource(strings = {
                "fe_frm_fd_1_v1", "fe_frm_fd_2_v1", "fe_frm_fd_3_v1",
                "fe_frm_fd_4_v1", "fe_frm_fd_5_v1", "fe_frm_fd_6_v1"})
        @DisplayName("实查的 6 张动态数据表全部识别为受保护")
        void realDynamicTables_areProtected(String table) {
            assertTrue(guard.isProtectedDynamicTable(table), table + " 必须受保护");
            assertTrue(guard.isDynamicDataTableShape(table), table + " 应匹配 fe_frm_<formKey>_v<n> 形态");
        }

        @Test
        @DisplayName("🔴 带引号/带 schema/大写的写法同样识别为受保护（不能靠改写法绕过）")
        void normalizationCannotBeBypassed() {
            // 这三种写法在 PG 里都指向同一张表，任何一种漏判都是可利用的绕过
            assertTrue(guard.isProtectedDynamicTable("\"fe_frm_fd_1_v1\""), "带双引号必须仍受保护");
            assertTrue(guard.isProtectedDynamicTable("public.fe_frm_fd_1_v1"), "带 schema 前缀必须仍受保护");
            assertTrue(guard.isProtectedDynamicTable("FE_FRM_FD_1_V1"), "大写必须仍受保护");
            assertTrue(guard.isProtectedDynamicTable("  fe_frm_fd_1_v1  "), "带空白必须仍受保护");
        }

        @Test
        @DisplayName("🔴 前缀溢出防护：fe_frm_physical_table_evil 不是元数据表，必须受保护")
        void metadataNamePrefixOverflow_isProtected() {
            // 🔴 这是清单示例代码里 startsWith(meta) 写法会漏掉的攻击面：
            //    用 startsWith 判定，fe_frm_physical_table_evil_backup 会被当成元数据表放行。
            //    本实现用 Set.contains 精确匹配，此用例钉死这个区别。
            assertFalse(guard.isDynamicDataTableShape("fe_frm_physical_table_evil"));
            assertTrue(guard.isProtectedDynamicTable("fe_frm_physical_table_evil"),
                    "元数据表名的超集必须仍受保护，否则是一个真实绕过");
        }

        @Test
        @DisplayName("🔴 未知 fe_frm_ 表默认拒绝（fail-closed：新增形态不会因漏配而裸奔）")
        void unknownFrmTable_defaultsToProtected() {
            assertTrue(guard.isProtectedDynamicTable("fe_frm_brand_new_thing"),
                    "未登记的 fe_frm_ 表必须默认受保护 —— 漏配的后果是元数据漂移");
            assertFalse(guard.isDynamicDataTableShape("fe_frm_brand_new_thing"),
                    "它不匹配 _v<n> 形态，错误提示应走「未知表」分支");
        }

        @Test
        @DisplayName("非 fe_frm_ 表一律不受保护")
        void normalTables_notProtected() {
            assertFalse(guard.isProtectedDynamicTable("sys_config"));
            assertFalse(guard.isProtectedDynamicTable("sys_menu"));
            assertFalse(guard.isProtectedDynamicTable("public.sys_role"));
        }
    }

    @Nested
    @DisplayName("② 元数据表放行 —— 🔴 防「一刀切」的关键")
    class MetadataTablePassthrough {

        @ParameterizedTest(name = "{0} 必须放行")
        @ValueSource(strings = {
                "fe_frm_physical_table", "fe_frm_field_meta", "fe_frm_table_sync_status",
                "fe_frm_ddl_log", "fe_frm_field_rename_map", "fe_frm_sub_table",
                "fe_frm_migration_log"})
        @DisplayName("7 张元数据表全部识别为不受保护")
        void allRealMetadataTables_passthrough(String table) {
            assertFalse(guard.isProtectedDynamicTable(table),
                    "🔴 " + table + " 是元数据表，被一刀切锁死就是权限事故");
            assertDoesNotThrow(() -> guard.assertNotDynamicFormTable(table),
                    "🔴 " + table + " 的结构操作必须被放行");
        }

        @Test
        @DisplayName("元数据表清单与实查结果完全一致，无遗漏无多余")
        void metadataList_matchesReality() {
            // 实查 information_schema.tables 得到 7 张；
            // 若将来新增元数据表却忘了补进清单，那张表会被当成数据表锁死。
            assertEquals(REAL_METADATA_TABLES.size(), DynamicTableGuard.METADATA_TABLES.size(),
                    "元数据表数量变化说明有新增表未登记，或有登记项已不存在");
            assertTrue(DynamicTableGuard.METADATA_TABLES.containsAll(REAL_METADATA_TABLES),
                    "实查到的元数据表必须全在放行清单里");
        }

        @Test
        @DisplayName("元数据表的大写/带引号写法同样放行")
        void metadataTableNormalization() {
            assertFalse(guard.isProtectedDynamicTable("FE_FRM_FIELD_META"));
            assertFalse(guard.isProtectedDynamicTable("public.fe_frm_physical_table"));
            assertFalse(guard.isProtectedDynamicTable("\"fe_frm_sub_table\""));
        }
    }

    // ==================== 第二层：结构操作断言 ====================

    @Nested
    @DisplayName("③ assertNotDynamicFormTable —— 结构操作断言")
    class StructureAssertion {

        @Test
        @DisplayName("🔴 对动态表做结构操作被拒，且错误信息含「表单物理表受保护」")
        void dynamicTableStructureOp_rejected() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> guard.assertNotDynamicFormTable("fe_frm_fd_1_v1"));
            assertTrue(ex.getMessage().contains("表单物理表受保护"),
                    "错误信息必须含可检索的关键字，实际: " + ex.getMessage());
            assertTrue(ex.getMessage().contains("fe_frm_fd_1_v1"),
                    "错误信息必须点名具体表名，否则用户不知道该去哪儿改");
        }

        @Test
        @DisplayName("🔴 元数据表结构操作被放行（反向验收：不能只测拒绝）")
        void metadataTableStructureOp_allowed() {
            assertDoesNotThrow(() -> guard.assertNotDynamicFormTable("fe_frm_physical_table"),
                    "🔴 元数据表必须放行");
            assertDoesNotThrow(() -> guard.assertNotDynamicFormTable("fe_frm_field_meta"));
            assertDoesNotThrow(() -> guard.assertNotDynamicFormTable("fe_frm_ddl_log"));
        }

        @Test
        @DisplayName("普通表结构操作放行")
        void normalTable_allowed() {
            assertDoesNotThrow(() -> guard.assertNotDynamicFormTable("sys_config"));
            assertDoesNotThrow(() -> guard.assertNotDynamicFormTable(null),
                    "null 应放行 —— 调用方可能还没解析出表名，不该在这里误伤");
        }
    }

    // ==================== 第三层：SQL 语句拦截 ====================

    @Nested
    @DisplayName("④ SQL 工作台拦截 —— DDL 必须被拒")
    class SqlDdlInterception {

        @ParameterizedTest(name = "拦截: {0}")
        @ValueSource(strings = {
                // —— 解析器能识别的常规 DDL ——
                "DROP TABLE fe_frm_fd_1_v1",
                "ALTER TABLE fe_frm_fd_1_v1 DROP COLUMN f_title",
                "ALTER TABLE fe_frm_fd_1_v1 ADD COLUMN f_new VARCHAR(64)",
                "ALTER TABLE fe_frm_fd_1_v1 ALTER COLUMN f_title TYPE VARCHAR(10)",
                "ALTER TABLE fe_frm_fd_1_v1 RENAME TO fe_frm_fd_1_v2",
                "TRUNCATE TABLE fe_frm_fd_1_v1",
                "COMMENT ON TABLE fe_frm_fd_1_v1 IS 'hacked'",
                "ALTER TABLE fe_frm_fd_1_v1 OWNER TO postgres",
                "ALTER TABLE ONLY fe_frm_fd_1_v1 DROP CONSTRAINT fk_1",
                // —— 🔴 解析器有缺口，靠词法兜底的场景 ——
                "CREATE INDEX idx_x ON fe_frm_fd_1_v1 (f_title)",
                "CREATE UNIQUE INDEX idx_x ON public.fe_frm_fd_1_v1 (f_title) WHERE f_title IS NOT NULL",
                "CREATE TRIGGER tg BEFORE INSERT ON fe_frm_fd_1_v1 FOR EACH ROW EXECUTE FUNCTION f()",
                // —— 绕过写法：引号 / schema / 大写 ——
                "DROP TABLE \"fe_frm_fd_1_v1\"",
                "DROP TABLE public.fe_frm_fd_1_v1",
                "DROP TABLE FE_FRM_FD_1_V1",
                // —— 混合语句中的 DDL ——
                "SELECT 1; DROP TABLE fe_frm_fd_1_v1"})
        @DisplayName("🔴 对动态数据表的 DDL 一律被拦截")
        void ddlOnDynamicTable_rejected(String sql) {
            List<String> violations = guard.findDdlViolations(sql);
            assertFalse(violations.isEmpty(),
                    "🔴 漏放：「" + sql + "」应被拦截，但它通过了校验");
            assertTrue(violations.contains("fe_frm_fd_1_v1"),
                    "违规表名应含 fe_frm_fd_1_v1，实际: " + violations);
        }

        @Test
        @DisplayName("🔴 重命名 INTO 动态表形态也被拦截（目标表名解析器取不到，靠词法兜底）")
        void renameIntoDynamicShape_rejected() {
            List<String> violations =
                    guard.findDdlViolations("ALTER TABLE sys_config RENAME TO fe_frm_fd_9_v1");
            assertFalse(violations.isEmpty(), "把普通表改名成动态表形态同样必须拦截");
        }

        @Test
        @DisplayName("🔴 外键 REFERENCES 动态表被拦截")
        void foreignKeyReferencingDynamicTable_rejected() {
            List<String> violations = guard.findDdlViolations(
                    "ALTER TABLE sys_config ADD CONSTRAINT fk_1 FOREIGN KEY (x) "
                            + "REFERENCES fe_frm_fd_1_v1(id)");
            assertFalse(violations.isEmpty(),
                    "🔴 建指向动态表的外键会绑死其结构，必须拦截");
        }
    }

    @Nested
    @DisplayName("⑤ SQL 工作台放行 —— 🔴 防误伤")
    class SqlPassthrough {

        @ParameterizedTest(name = "放行 DML: {0}")
        @ValueSource(strings = {
                "SELECT * FROM fe_frm_fd_1_v1",
                "SELECT * FROM fe_frm_fd_1_v1 WHERE f_title = 'a'",
                "SELECT COUNT(*) FROM public.fe_frm_fd_1_v1",
                "INSERT INTO fe_frm_fd_1_v1 (f_title) VALUES ('x')",
                "UPDATE fe_frm_fd_1_v1 SET f_title = 'y' WHERE id = 1",
                "DELETE FROM fe_frm_fd_1_v1 WHERE id = 1"})
        @DisplayName("🔴 动态数据表的业务数据操作必须放行（这是系统的正常功能）")
        void dmlOnDynamicTable_allowed(String sql) {
            assertTrue(guard.findDdlViolations(sql).isEmpty(),
                    "🔴 误伤：「" + sql + "」是正常业务数据操作，不该被拦");
        }

        @ParameterizedTest(name = "放行: {0}")
        @ValueSource(strings = {
                // —— 🔴 元数据表的 DDL 必须放行，这是反向验收 ——
                "ALTER TABLE fe_frm_physical_table DROP COLUMN form_key",
                "CREATE INDEX idx_pt ON fe_frm_physical_table (form_key)",
                "ALTER TABLE fe_frm_field_meta ADD COLUMN lifecycle VARCHAR(16)",
                "ALTER TABLE fe_frm_field_meta ALTER COLUMN lifecycle TYPE VARCHAR(32)",
                "DROP TABLE fe_frm_ddl_log",
                "TRUNCATE TABLE fe_frm_migration_log",
                "COMMENT ON TABLE fe_frm_sub_table IS '子表'",
                // —— 普通表的 DDL ——
                "DROP TABLE sys_config",
                "ALTER TABLE sys_config ADD COLUMN remark VARCHAR(255)",
                "CREATE TABLE sys_new_table (id BIGINT)",
                "TRUNCATE TABLE sys_menu"})
        @DisplayName("🔴 元数据表与普通表的 DDL 必须放行")
        void ddlOnMetadataAndNormalTable_allowed(String sql) {
            assertTrue(guard.findDdlViolations(sql).isEmpty(),
                    "🔴 误伤：「" + sql + "」应被放行");
        }

        @Test
        @DisplayName("🔴 字符串字面量里提到表名不被误判")
        void stringLiteralMention_notFalsePositive() {
            // SELECT 'fe_frm_fd_1_v1' 是一次完全合法的数据读取。
            // 若词法扫描没有剥离字符串字面量，这里会被误伤。
            assertTrue(guard.findDdlViolations("SELECT 'fe_frm_fd_1_v1' AS t").isEmpty());
            assertTrue(guard.findDdlViolations("SELECT 'DROP TABLE fe_frm_fd_1_v1' AS t").isEmpty(),
                    "🔴 字符串里的 DROP 文本不是真正的语句");
        }

        @Test
        @DisplayName("🔴 注释里提到表名不被误判")
        void commentMention_notFalsePositive() {
            assertTrue(guard.findDdlViolations("SELECT 1 -- fe_frm_fd_1_v1").isEmpty());
            assertTrue(guard.findDdlViolations("SELECT 1 /* fe_frm_fd_1_v1 DROP TABLE */").isEmpty());
        }

        @Test
        @DisplayName("🔴 注释里藏 DDL 不构成绕过（注释不是语句）")
        void commentHiddenDdl_isNoop() {
            // 与旧实现「一律拒绝含注释的 SQL」不同：JSqlParser 能正确区分。
            // 这里断言的是「注释内容不会被执行」——即不产生违规，也不影响正常解析。
            assertTrue(guard.findDdlViolations("SELECT 1 -- DROP TABLE fe_frm_fd_1_v1\n").isEmpty());
        }

        @Test
        @DisplayName("CTE 读动态表放行；CTE 之后的 DDL 被拦截")
        void cteHandling() {
            assertTrue(guard.findDdlViolations(
                    "WITH t AS (SELECT * FROM fe_frm_fd_1_v1) SELECT * FROM t").isEmpty());
            // 🔴 回归用例：实测这段 SQL 会让 JSqlParser 整体解析失败，
            //    而整段首关键字是 WITH。若兜底只判「整段首关键字」，
            //    后面的 DROP TABLE 就会被放行 —— 这是一个真实绕过。
            assertFalse(guard.findDdlViolations(
                            "WITH t AS (SELECT 1) DROP TABLE fe_frm_fd_1_v1").isEmpty(),
                    "🔴 解析失败时的兜底必须按分号切段逐段判定，不能只看整段首关键字");
        }

        @Test
        @DisplayName("🔴 在 fe_frm_ 命名空间里新建表被拒（防止占名 squatting）")
        void creatingTableInFrmNamespace_rejected() {
            // 允许在表单命名空间里随手建表，等于给元数据漂移埋雷：
            // 一张名字像数据表、实则无人管理的表会混进表列表，管理员分不清谁管它。
            List<String> violations = guard.findDdlViolations(
                    "CREATE TABLE fe_frm_new_meta_table (id BIGINT)");
            assertFalse(violations.isEmpty(),
                    "🔴 fe_frm_ 命名空间只允许已登记的 7 张元数据表，不允许新建");
        }

        @Test
        @DisplayName("🔴 元数据表名不能通过新建来伪造（只放行已存在的那 7 张）")
        void cannotImpersonateMetadataTable() {
            assertFalse(guard.findDdlViolations(
                    "CREATE TABLE fe_frm_physical_table_x (id BIGINT)").isEmpty());
        }

        @Test
        @DisplayName("SELECT INTO 建新表读动态表：读操作放行（不改动源表结构）")
        void selectInto_readingDynamicTable() {
            assertTrue(guard.findDdlViolations("SELECT * INTO t_backup FROM fe_frm_fd_1_v1").isEmpty(),
                    "读取动态表数据另存为新表不改源表结构，放行");
        }
    }

    @Nested
    @DisplayName("⑥ 边界与失败方向")
    class EdgeCases {

        @Test
        @DisplayName("空/null SQL 不产生违规也不抛异常")
        void emptySql_safe() {
            assertTrue(guard.findDdlViolations(null).isEmpty());
            assertTrue(guard.findDdlViolations("").isEmpty());
            assertTrue(guard.findDdlViolations("   ").isEmpty());
            assertTrue(guard.findDdlViolations(";").isEmpty());
        }

        @Test
        @DisplayName("🔴 解析失败的 SQL 不被放过（fail-closed）")
        void parseFailure_stillChecked() {
            // 实测 CREATE UNIQUE INDEX … WHERE … 会让 JSqlParser 整体解析失败。
            // 若此时直接放行，就等于给「建索引绕过」开了后门。
            String sql = "CREATE UNIQUE INDEX idx_x ON fe_frm_fd_1_v1 (f_title) WHERE f_title IS NOT NULL";
            assertFalse(guard.findDdlViolations(sql).isEmpty(),
                    "🔴 解析失败时必须退化词法判定，不能放行");
        }

        @Test
        @DisplayName("以 create 开头的普通表名不被当成 DDL")
        void createPrefixedTableName_notTreatedAsDdl() {
            // createtable_x 不以「create + 分隔符」开头，不该被判成 DDL
            assertTrue(guard.findDdlViolations("SELECT * FROM createtable_x").isEmpty());
        }

        @Test
        @DisplayName("美元引用函数体里的表名不被误判")
        void dollarQuotedBody_notFalsePositive() {
            assertTrue(guard.findDdlViolations(
                    "SELECT $$ DROP TABLE fe_frm_fd_1_v1 $$ AS body").isEmpty());
        }

        @Test
        @DisplayName("assertNoDdlOnDynamicFormTables 抛出的异常信息可检索")
        void assertMethod_throwsSearchableMessage() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> guard.assertNoDdlOnDynamicFormTables("DROP TABLE fe_frm_fd_1_v1"));
            assertTrue(ex.getMessage().contains("表单物理表受保护"), ex.getMessage());
            assertTrue(ex.getMessage().contains("fe_frm_fd_1_v1"), ex.getMessage());
        }

        @Test
        @DisplayName("normalizeTableName 返回归一化结果")
        void normalizeTableName() {
            assertEquals("fe_frm_fd_1_v1", guard.normalizeTableName("\"public\".\"fe_frm_fd_1_v1\""));
            org.junit.jupiter.api.Assertions.assertThrows(ServiceException.class,
                    () -> guard.normalizeTableName("  "));
        }
    }
}