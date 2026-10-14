package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * G2 行级子表物理化 —— FormSubTableManagerService 子表 DDL 引擎测试
 *
 * 意图：验证子表物理化的表名生成 / 建表 SQL / 幂等快路径：
 *   1. 子表名 fe_frm_<key>_<field>_v<n> 限长 60
 *   2. 建表 SQL 含系统列 + f_ 业务列 + row_no 唯一约束
 *   3. schema 无 physical 字段 → 零 DB 交互
 *   4. 登记快照列一致 → 零 DDL（幂等快路径）
 *   5. 登记快照缺失 → 建表 + 登记 upsert
 *   6. 快照列漂移（缺列）→ ADD COLUMN 补齐
 *
 * 开发日期：2026-10-03
 * 作者：chenweihua
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class FormSubTableManagerServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    /** 20261014-chenweihua（F6.4 收尾）：子表 DDL 改走统一执行器，DDL 断言改到它身上 */
    @Mock
    private JdbcTemplateDdlExecutor ddlExecutor;

    private FormSubTableManagerService service;

    private FormSchema.FieldSchema subField;

    @BeforeEach
    void setUp() {
        service = new FormSubTableManagerService(jdbcTemplate, new ObjectMapper(), ddlExecutor);
        subField = new FormSchema.FieldSchema();
        subField.setFieldName("items");
        subField.setTitle("明细");
        subField.setWidgetType("tableForm");
        subField.setPhysical(true);
        FormSchema.FieldSchema g = new FormSchema.FieldSchema();
        g.setFieldName("goodsName");
        g.setTitle("品名");
        g.setWidgetType("input");
        g.setDbType("VARCHAR");
        g.setDbLength(255);
        g.setDbDecimal(0);
        g.setNullable(0);
        FormSchema.FieldSchema q = new FormSchema.FieldSchema();
        q.setFieldName("qty");
        q.setTitle("数量");
        q.setWidgetType("number");
        q.setDbType("NUMERIC");
        q.setDbLength(18);
        q.setDbDecimal(4);
        q.setNullable(1);
        subField.setSubFields(List.of(g, q));
    }

    private FormSchema buildSchema() {
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_1");
        schema.setFormVersion(1);
        schema.setFormName("采购申请");
        FormSchema.FieldSchema name = new FormSchema.FieldSchema();
        name.setFieldName("name");
        name.setWidgetType("input");
        schema.setFields(new ArrayList<>(List.of(name, subField)));
        return schema;
    }

    // ===================== 表名生成 =====================

    @Test
    void generateSubTableName_normal() {
        assertEquals("fe_frm_fd_1_items_v1",
            FormSubTableManagerService.generateSubTableName("fd_1", "items", 1));
    }

    @Test
    void generateSubTableName_tooLong_truncatedWithHash() {
        String longKey = "fd_" + "a".repeat(20);              // 23 字符（sanitizeFormKey 允许超长截断）
        String longField = "detailItemsColumn" + "y".repeat(10); // 27 字符（≤41 字段名校验上限）
        String name = FormSubTableManagerService.generateSubTableName(longKey, longField, 1);
        assertTrue(name.length() <= 60, "子表名超出 60 字符: " + name);
        assertTrue(name.startsWith("fe_frm_"), "子表名必须以 fe_frm_ 开头: " + name);
    }

    // ===================== 建表 SQL =====================

    @Test
    void generateCreateSubTableSql_containsSystemAndBizColumns() {
        String sql = FormSubTableManagerService.generateCreateSubTableSql("fe_frm_fd_1_items_v1", subField);
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS \"fe_frm_fd_1_items_v1\""));
        assertTrue(sql.contains("inst_id") && sql.contains("step_id"));
        assertTrue(sql.contains("row_no"));
        assertTrue(sql.contains("del_flag"));
        assertTrue(sql.contains("f_goodsName"));
        assertTrue(sql.contains("VARCHAR(255)"));
        assertTrue(sql.contains("f_qty"));
        assertTrue(sql.contains("NUMERIC(18,4)"));
        assertTrue(sql.contains("UNIQUE (inst_id, step_id, row_no)"));
    }

    // ===================== 物理字段过滤 =====================

    @Test
    void physicalFields_filtersOnlyPhysical() {
        List<FormSchema.FieldSchema> physicals =
            FormSubTableManagerService.physicalFields(buildSchema());
        assertEquals(1, physicals.size());
        assertEquals("items", physicals.get(0).getFieldName());
    }

    // ===================== ensureSubTables =====================

    /**
     * 无 physical 字段 → 零 DB 交互
     */
    @Test
    void ensureSubTables_noPhysical_noDbAccess() {
        FormSchema onlyPlain = new FormSchema();
        onlyPlain.setFormKey("fd_1");
        onlyPlain.setFormVersion(1);
        FormSchema.FieldSchema name = new FormSchema.FieldSchema();
        name.setFieldName("name");
        name.setWidgetType("input");
        onlyPlain.setFields(List.of(name));

        service.ensureSubTables(onlyPlain, "user001");

        verifyNoInteractions(jdbcTemplate, ddlExecutor);
    }

    /**
     * 登记快照缺失 → 建表（CREATE TABLE IF NOT EXISTS）+ 登记 upsert，无 ADD COLUMN
     */
    @Test
    void ensureSubTables_noSnapshot_createsTableAndRegisters() {
        when(jdbcTemplate.queryForList(eq(FormSubTableManagerService.SNAPSHOT_SQL),
            eq("fd_1"), eq(1), eq("items"))).thenReturn(new ArrayList<>());

        service.ensureSubTables(buildSchema(), "user001");

        // 建表 DDL 走统一执行器（20261014-chenweihua F6.4）
        verify(ddlExecutor, atLeastOnce()).execute(
            argThat((String s) -> s != null && s.startsWith("CREATE TABLE IF NOT EXISTS ")),
            any(), any(), any(), any(), any());
        // 新表全量建列，不产生 ADD COLUMN
        verify(ddlExecutor, never()).execute(
            argThat((String s) -> s != null && s.startsWith("ALTER TABLE ")),
            any(), any(), any(), any(), any());
    }

    /**
     * 登记快照列一致 → 零 DDL（幂等快路径）
     */
    @Test
    void ensureSubTables_snapshotMatched_skipsDdl() {
        mapSnapshotWithCols("fe_frm_fd_1_items_v1",
            new ArrayList<>(FormSubTableManagerService.buildSubColumns(subField).keySet()));

        service.ensureSubTables(buildSchema(), "user001");

        // 零 DDL：执行器一次都不该被调用（20261014-chenweihua F6.4）
        verifyNoInteractions(ddlExecutor);
        // 不应触发 information_schema 列查询
        verify(jdbcTemplate, never()).queryForList(eq(FormSubTableManagerService.COLUMN_SQL), (Object[]) any());
    }

    /**
     * 快照列漂移（缺 qty 列）→ ADD COLUMN IF NOT EXISTS 补齐并更新登记
     */
    @Test
    void ensureSubTables_snapshotMissingColumn_addsColumn() {
        List<String> staleCols = new ArrayList<>(
            FormSubTableManagerService.buildSubColumns(subField).keySet());
        staleCols.remove("f_qty");
        mapSnapshotWithCols("fe_frm_fd_1_items_v1", staleCols);
        // 物理表真实列 = 与旧快照一致（缺 f_qty）
        java.util.List<Map<String, Object>> colRows = staleCols.stream()
            .map(c -> java.util.Collections.<String, Object>singletonMap("column_name", c))
            .toList();
        when(jdbcTemplate.queryForList(eq(FormSubTableManagerService.COLUMN_SQL),
            eq("fe_frm_fd_1_items_v1"))).thenReturn(colRows);

        service.ensureSubTables(buildSchema(), "user001");

        verify(ddlExecutor, atLeastOnce()).execute(
            argThat((String s) -> s != null && s.contains("ADD COLUMN IF NOT EXISTS \"f_qty\"")),
            any(), any(), any(), any(), any());
    }

    /** 装配"快照存在"的 mock：table_name + schema_json（列名数组） */
    private void mapSnapshotWithCols(String tableName, List<String> cols) {
        when(jdbcTemplate.queryForList(eq(FormSubTableManagerService.SNAPSHOT_SQL),
            eq("fd_1"), eq(1), eq("items"))).thenReturn(
                new ArrayList<>(List.of(Map.of(
                    "table_name", tableName,
                    "schema_json", cols
                ))));
    }
}