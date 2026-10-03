package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * G2 行级子表物理化 —— FormSchemaParser 解析能力测试
 *
 * 意图：验证新增的 tableForm 组件 physical 标记解析：
 *   1. physical:true 时正确解析子表内部字段（tableFormColumn.children → subFields）
 *   2. 未标记 physical 时保持旧行为（physical=false、subFields 为空）
 *   3. children 跨列字段名去重、$required 映射 nullable
 *   4. loadFromMetadata 能从 schema_json 快照回读 physical/subFields
 *
 * 开发日期：2026-10-03
 * 作者：chenweihua
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class FormSchemaParserTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private FormSchemaParser parser;

    @BeforeEach
    void setUp() {
        parser = new FormSchemaParser(jdbcTemplate, new ObjectMapper());
    }

    /**
     * physical 标记 + children 子字段正确解析
     */
    @Test
    void parseTableForm_physicalTrue_parsesSubFields() throws Exception {
        String json = "{\"rule\":["
            + "{\"type\":\"input\",\"field\":\"name\",\"title\":\"名称\"},"
            + "{\"type\":\"tableForm\",\"field\":\"items\",\"title\":\"明细\",\"physical\":true,"
            + "\"children\":["
            + "{\"type\":\"tableFormColumn\",\"props\":{\"label\":\"品名\",\"required\":true},"
            + "\"children\":[{\"type\":\"input\",\"field\":\"goodsName\",\"title\":\"品名\",\"$required\":true}]},"
            + "{\"type\":\"tableFormColumn\",\"props\":{\"label\":\"数量\"},"
            + "\"children\":[{\"type\":\"number\",\"field\":\"qty\",\"title\":\"数量\"}]}"
            + "]}]}";

        FormSchema schema = parser.parseFormContentJson(json, 1, 1, "测试表单");

        assertEquals(2, schema.getFields().size());
        FormSchema.FieldSchema items = schema.getFields().get(1);
        assertEquals("items", items.getFieldName());
        assertEquals("tableForm", items.getWidgetType());
        assertTrue(items.getPhysical());

        List<FormSchema.FieldSchema> subs = items.getSubFields();
        assertNotNull(subs);
        assertEquals(2, subs.size());
        // 第一个子字段：input + $required → nullable=0
        assertEquals("goodsName", subs.get(0).getFieldName());
        assertEquals("input", subs.get(0).getWidgetType());
        assertEquals(0, subs.get(0).getNullable());
        // 第二个子字段：number → NUMERIC(18,4)
        assertEquals("qty", subs.get(1).getFieldName());
        assertEquals("number", subs.get(1).getWidgetType());
        assertEquals("NUMERIC", subs.get(1).getDbType());
    }

    /**
     * 未标记 physical → physical=false、subFields 为空（兼容旧行为）
     */
    @Test
    void parseTableForm_noPhysical_matchesLegacy() throws Exception {
        String json = "{\"rule\":["
            + "{\"type\":\"tableForm\",\"field\":\"items\",\"title\":\"明细\",\"children\":[]}]}";

        FormSchema schema = parser.parseFormContentJson(json, 1, 1, "测试表单");

        FormSchema.FieldSchema items = schema.getFields().get(0);
        assertFalse(items.getPhysical());
        assertTrue(items.getSubFields() == null || items.getSubFields().isEmpty());
    }

    /**
     * 跨 tableFormColumn 重复字段名 → 只保留第一个
     */
    @Test
    void parseTableForm_duplicateSubField_deduplicated() throws Exception {
        String json = "{\"rule\":["
            + "{\"type\":\"tableForm\",\"field\":\"items\",\"title\":\"明细\",\"physical\":true,"
            + "\"children\":["
            + "{\"type\":\"tableFormColumn\",\"children\":[{\"type\":\"input\",\"field\":\"a\",\"title\":\"A\"}]},"
            + "{\"type\":\"tableFormColumn\",\"children\":[{\"type\":\"input\",\"field\":\"a\",\"title\":\"A2\"},{\"type\":\"input\",\"field\":\"b\",\"title\":\"B\"}]}"
            + "]}]}";

        FormSchema schema = parser.parseFormContentJson(json, 1, 1, "测试表单");

        List<FormSchema.FieldSchema> subs = schema.getFields().get(0).getSubFields();
        assertEquals(2, subs.size());
        assertEquals("a", subs.get(0).getFieldName());
        assertEquals("A", subs.get(0).getTitle());
        assertEquals("b", subs.get(1).getFieldName());
    }

    /**
     * children 字段为空/null → subFields 为空（健壮性）
     */
    @Test
    void parseTableForm_invalidChildren_returnsEmpty() throws Exception {
        String json = "{\"rule\":["
            + "{\"type\":\"tableForm\",\"field\":\"items\",\"title\":\"明细\",\"physical\":true}]}";

        FormSchema schema = parser.parseFormContentJson(json, 1, 1, "测试表单");

        FormSchema.FieldSchema items = schema.getFields().get(0);
        assertTrue(items.getPhysical());
        assertTrue(items.getSubFields() == null || items.getSubFields().isEmpty());
    }

    /**
     * loadFromMetadata 从 schema_json 快照回读 physical / subFields
     */
    @Test
    void loadFromMetadata_readsPhysicalAndSubFields() {
        Map<String, Object> metaItems = new HashMap<>();
        metaItems.put("fieldName", "items");
        metaItems.put("title", "明细");
        metaItems.put("widgetType", "tableForm");
        metaItems.put("physical", true);
        List<Map<String, Object>> subMeta = new ArrayList<>();
        Map<String, Object> sub1 = new HashMap<>();
        sub1.put("fieldName", "goodsName");
        sub1.put("widgetType", "input");
        sub1.put("dbType", "VARCHAR");
        sub1.put("dbLength", 255);
        sub1.put("dbDecimal", 0);
        sub1.put("nullable", 0);
        subMeta.add(sub1);
        metaItems.put("subFields", subMeta);

        org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO po =
            new org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO();
        po.setFormKey("fd_1");
        po.setFormVersion(1);
        po.setTableComment("测试");
        po.setSchemaJson(new ArrayList<>(List.of(
            Map.of("fieldName", "name", "title", "名称", "widgetType", "input", "dbType", "VARCHAR"),
            metaItems
        )));

        FormSchema schema = parser.loadFromMetadata(po);

        assertEquals(2, schema.getFields().size());
        FormSchema.FieldSchema items = schema.getFields().get(1);
        assertTrue(items.getPhysical());
        assertEquals(1, items.getSubFields().size());
        assertEquals("goodsName", items.getSubFields().get(0).getFieldName());
        assertEquals(0, items.getSubFields().get(0).getNullable());
    }
}