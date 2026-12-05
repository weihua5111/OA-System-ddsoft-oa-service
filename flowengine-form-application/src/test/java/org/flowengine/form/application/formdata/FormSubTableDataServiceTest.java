package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * G2 行级子表物理化 —— FormSubTableDataService 子表数据级联测试
 *
 * 意图：验证物理化子表的数据读写语义：
 *   1. 保存 = (inst_id, step_id) 全量替换：先 DELETE 再批量 INSERT（幂等）
 *   2. 行号 row_no 从 0 递增，与前端数组下标一致
 *   3. 读取 = 按 row_no 升序回填数组，去掉系统列、剥离 f_ 前缀
 *   4. JSONB 子字段值序列化存储、反序列化回读
 *
 * 开发日期：2026-10-03
 * 作者：chenweihua
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class FormSubTableDataServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private FormSubTableDataService service;

    private FormSchema schema;
    private FormSchema.FieldSchema items;

    @BeforeEach
    void setUp() {
        service = new FormSubTableDataService(jdbcTemplate, new ObjectMapper());
        schema = new FormSchema();
        schema.setFormKey("fd_1");
        schema.setFormVersion(1);
        schema.setFormName("采购申请");

        items = new FormSchema.FieldSchema();
        items.setFieldName("items");
        items.setWidgetType("tableForm");
        items.setPhysical(true);

        FormSchema.FieldSchema g = new FormSchema.FieldSchema();
        g.setFieldName("goodsName");
        g.setWidgetType("input");
        g.setDbType("VARCHAR");
        g.setDbLength(255);
        g.setDbDecimal(0);
        FormSchema.FieldSchema q = new FormSchema.FieldSchema();
        q.setFieldName("qty");
        q.setWidgetType("number");
        q.setDbType("NUMERIC");
        q.setDbLength(18);
        q.setDbDecimal(4);
        FormSchema.FieldSchema tags = new FormSchema.FieldSchema();
        tags.setFieldName("tags");
        tags.setWidgetType("checkbox");
        tags.setDbType("JSONB");
        tags.setDbLength(0);
        tags.setDbDecimal(0);
        items.setSubFields(List.of(g, q, tags));
        schema.setFields(List.of(items));
    }

    // ===================== 保存 =====================

    @Test
    void saveSubTables_replacesRowsByInstStep() {
        Map<String, Object> formData = new HashMap<>();
        Map<String, Object> r0 = new LinkedHashMap<>();
        r0.put("goodsName", "螺丝");
        r0.put("qty", 100);
        r0.put("tags", List.of("标准件"));
        Map<String, Object> r1 = new LinkedHashMap<>();
        r1.put("goodsName", "垫片");
        r1.put("qty", 50);
        formData.put("items", List.of(r0, r1));

        service.saveSubTables(schema, "inst001", "step001", formData, "user001");

        // 全量替换：先 DELETE
        verify(jdbcTemplate).update(
            argThat(s -> s != null && s.startsWith("DELETE FROM \"fe_frm_fd_1_items_v1\"")),
            eq("inst001"), eq("step001"), eq(TenantHelper.getTenantIdOrDefault()));
        // 批量 INSERT 两行
        verify(jdbcTemplate).batchUpdate(
            argThat(s -> s != null && s.startsWith("INSERT INTO \"fe_frm_fd_1_items_v1\"")),
            argThat((java.util.List<Object[]> batch) -> batch.size() == 2));
    }

    @Test
    void saveSubTables_rowNoIncrementAndJsonSerialized() {
        Map<String, Object> formData = new HashMap<>();
        Map<String, Object> r0 = new LinkedHashMap<>();
        r0.put("goodsName", "螺丝");
        r0.put("qty", 100);
        r0.put("tags", List.of("a", "b"));
        formData.put("items", List.of(r0));

        service.saveSubTables(schema, "inst001", "step001", formData, "user001");

        verify(jdbcTemplate).batchUpdate(
            argThat(s -> {
                // P0-1：列名必须保留引号（camelCase 字段 goodsName → 列 "f_goodsName"，
                // 不加引号会被 PG 折叠成小写导致 INSERT 报「列不存在」）
                if (s == null || !s.startsWith("INSERT INTO")) {
                    return false;
                }
                return s.contains("\"f_goodsName\"") && s.contains("\"f_qty\"") && s.contains("\"f_tags\"");
            }),
            argThat((java.util.List<Object[]> batch) -> {
                Object[] p = batch.get(0);
                // 参数序：inst_id, step_id, form_key, form_version, row_no, f_goodsName, f_qty, f_tags, create_by, update_by, del_flag, tenant_id
                assertEquals("inst001", p[0]);
                assertEquals("step001", p[1]);
                assertEquals("fd_1", p[2]);
                assertEquals(1, p[3]);
                assertEquals(0, p[4]);          // row_no 从 0 开始（与前端数组下标一致）
                assertEquals("螺丝", p[5]);
                assertEquals(100, p[6]);
                assertEquals("[\"a\",\"b\"]", p[7]);  // JSONB 数组序列化为 JSON 字符串
                assertEquals("user001", p[8]);
                assertEquals("user001", p[9]);
                return true;
            }));
    }

    @Test
    void saveSubTables_nullOrNonList_onlyDeletes() {
        Map<String, Object> formData = new HashMap<>();
        formData.put("items", "not-a-list");

        service.saveSubTables(schema, "inst001", "step001", formData, "user001");

        verify(jdbcTemplate).update(anyString(), eq("inst001"), eq("step001"), eq(TenantHelper.getTenantIdOrDefault()));
        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyList());
    }

    @Test
    void saveSubTables_emptyList_onlyDeletes() {
        Map<String, Object> formData = new HashMap<>();
        formData.put("items", new ArrayList<>());

        service.saveSubTables(schema, "inst001", "step001", formData, "user001");

        verify(jdbcTemplate).update(anyString(), eq("inst001"), eq("step001"), eq(TenantHelper.getTenantIdOrDefault()));
        verify(jdbcTemplate, never()).batchUpdate(anyString(), anyList());
    }

    // ===================== 读取 =====================

    @Test
    void loadSubTables_groupsRowsByField() throws Exception {
        List<Map<String, Object>> dbRows = new ArrayList<>();
        Map<String, Object> dbRow0 = new LinkedHashMap<>();
        dbRow0.put("id", 1L);
        dbRow0.put("inst_id", "inst001");
        dbRow0.put("row_no", 0);
        dbRow0.put("f_goodsName", "螺丝");
        dbRow0.put("f_qty", 100);
        dbRow0.put("f_tags", new org.postgresql.util.PGobject());
        dbRow0.put("del_flag", 0);
        ((org.postgresql.util.PGobject) dbRow0.get("f_tags")).setType("jsonb");
        ((org.postgresql.util.PGobject) dbRow0.get("f_tags")).setValue("[\"标准件\"]");
        dbRows.add(dbRow0);

        when(jdbcTemplate.queryForList(
            argThat(s -> s != null && s.startsWith("SELECT * FROM \"fe_frm_fd_1_items_v1\"")),
            eq("inst001"), eq("step001"), eq(TenantHelper.getTenantIdOrDefault()))).thenReturn(dbRows);

        Map<String, Object> out = service.loadSubTables(schema, "inst001", "step001");

        assertTrue(out.containsKey("items"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> arr = (List<Map<String, Object>>) out.get("items");
        assertEquals(1, arr.size());
        // 业务键去 f_ 前缀，系统列不出现在结果
        assertTrue(arr.get(0).containsKey("goodsName"));
        assertTrue(arr.get(0).containsKey("qty"));
        assertFalse(arr.get(0).containsKey("inst_id"));
        assertFalse(arr.get(0).containsKey("row_no"));
        // JSONB 反序列化为 List
        assertEquals(List.of("标准件"), arr.get(0).get("tags"));
    }

    @Test
    void loadSubTables_noRows_emptyArrayInMap() {
        // P0-3：无记录必须回填空数组（不能不放 key），调用方据此表达「清空明细」语义
        when(jdbcTemplate.queryForList(anyString(), eq("inst001"), eq("step001"), eq(TenantHelper.getTenantIdOrDefault())))
            .thenReturn(new ArrayList<>());

        Map<String, Object> out = service.loadSubTables(schema, "inst001", "step001");

        assertTrue(out.containsKey("items"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> arr = (List<Map<String, Object>>) out.get("items");
        assertTrue(arr.isEmpty(), "无记录时应回填空数组而非省略 key");
    }

    @Test
    void loadSubTables_tableMissing_skipsField() {
        when(jdbcTemplate.queryForList(anyString(), eq("inst001"), eq("step001"), eq(TenantHelper.getTenantIdOrDefault())))
            .thenThrow(new org.springframework.jdbc.BadSqlGrammarException("x", "SELECT * FROM \"fe_frm_fd_1_items_v1\"", new java.sql.SQLException("relation does not exist")));

        Map<String, Object> out = service.loadSubTables(schema, "inst001", "step001");

        assertTrue(out.isEmpty());
    }

    // ===================== 行转换纯函数 =====================

    @Test
    void toSubRowValue_stripsSystemColumnsAndPrefix() {
        Map<String, Object> dbRow = new LinkedHashMap<>();
        dbRow.put("id", 1L);
        dbRow.put("inst_id", "inst001");
        dbRow.put("step_id", "step001");
        dbRow.put("row_no", 0);
        dbRow.put("create_time", java.time.LocalDateTime.now());
        dbRow.put("f_goodsName", "螺丝");
        dbRow.put("f_qty", 100);

        Map<String, Object> rowValue = FormSubTableDataService.toSubRowValue(dbRow);

        assertEquals(2, rowValue.size());
        assertEquals("螺丝", rowValue.get("goodsName"));
        assertEquals(100, rowValue.get("qty"));
    }
}