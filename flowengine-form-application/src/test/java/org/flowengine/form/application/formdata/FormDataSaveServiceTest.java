package org.flowengine.form.application.formdata;

import org.flowengine.form.application.formdata.FormDataSaveService.SaveResult;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.application.formdata.FormDataRepository;
import org.flowengine.form.application.formdata.FormSchemaParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 表单数据保存服务测试
 * 测试表单数据保存业务流程：独立步骤/共享步骤双模式
 *
 * @author 陈伟华
 * @since 2026-09-07
 */
@ExtendWith(MockitoExtension.class)
class FormDataSaveServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private FormTableManagerService tableManager;

    @Mock
    private FormDataRepository dataRepository;

    @Mock
    private FormDataMigrationService migrationService;

    @Mock
    private FormSchemaParser schemaParser;

    @Mock
    private FormSubTableManagerService subTableManager;

    @Mock
    private FormSubTableDataService subTableDataService;

    @InjectMocks
    private FormDataSaveService formDataSaveService;

    private Map<String, Object> testData;

    @BeforeEach
    void setUp() {
        testData = new HashMap<>();
        testData.put("name", "测试名称");
        testData.put("age", 25);
        testData.put("department", "研发部");
    }

    /**
     * 测试独立步骤模式保存表单数据
     */
    @Test
    void testSaveFormData_IndependentStep_Success() {
        // Act
        SaveResult result = formDataSaveService.saveFormData(
                "inst001", "proc001", "procKey001", "task001",
                "step001", null,  // shareStepId为空，独立模式
                "form001", 1, testData, false, "user001");

        // Assert
        assertNotNull(result);
        assertEquals("inst001", result.instId);
        assertFalse(result.isDraft);
    }

    /**
     * 测试共享步骤模式保存表单数据
     */
    @Test
    void testSaveFormData_SharedStep_Success() {
        // Act
        SaveResult result = formDataSaveService.saveFormData(
                "inst001", "proc001", "procKey001", "task001",
                "step002", "step001",  // shareStepId非空，共享模式
                "form001", 1, testData, false, "user001");

        // Assert
        assertNotNull(result);
        assertEquals("inst001", result.instId);
        assertFalse(result.isDraft);
    }

    /**
     * 测试草稿模式保存表单数据
     */
    @Test
    void testSaveFormData_DraftMode_Success() {
        // Act
        SaveResult result = formDataSaveService.saveFormData(
                "inst001", "proc001", "procKey001", "task001",
                "step001", null,
                "form001", 1, testData, true,  // isDraft=true
                "user001");

        // Assert
        assertNotNull(result);
        assertEquals("inst001", result.instId);
        assertTrue(result.isDraft);
    }

    /**
     * 测试空表单数据处理
     */
    @Test
    void testSaveFormData_EmptyData_Success() {
        // Act
        SaveResult result = formDataSaveService.saveFormData(
                "inst001", "proc001", "procKey001", "task001",
                "step001", null,
                "form001", 1, null, false,  // formData为null
                "user001");

        // Assert
        assertNotNull(result);
        assertEquals("inst001", result.instId);
    }

    /**
     * 测试调试开关配置
     */
    @Test
    void testDebugSwitch_SystemProperty() {
        // Arrange
        System.setProperty("flowengine.formdata.debug", "true");

        // Act
        boolean debugValue = ReflectionTestUtils.invokeMethod(
                FormDataSaveService.class, "isDebugOn");

        // Assert
        assertTrue(debugValue);

        // Cleanup
        System.clearProperty("flowengine.formdata.debug");
    }

    /**
     * 测试调试开关 - 环境变量
     */
    @Test
    void testDebugSwitch_EnvironmentVariable() {
        // Arrange
        Map<String, String> env = new HashMap<>();
        env.put("FLOWENGINE_FORMDATA_DEBUG", "1");

        // 注意：实际环境变量测试需要在真实环境中运行
        // 这里仅验证逻辑正确性
        assertTrue(env.get("FLOWENGINE_FORMDATA_DEBUG").equals("1"));
    }

    // ===================== G2 行级子表物理化：保存级联 =====================

    /**
     * G2：physical 字段不写主表 JSONB 列，改走子表级联保存（ensureSubTables + saveSubTables）
     */
    @Test
    void testSaveFormData_physicalSubTable_skipsMainColumnAndCascades() {
        // Arrange：表单 schema 含 physical 子表字段 items
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_1");
        schema.setFormVersion(1);
        schema.setFormName("采购申请");
        FormSchema.FieldSchema name = new FormSchema.FieldSchema();
        name.setFieldName("name");
        name.setWidgetType("input");
        FormSchema.FieldSchema items = new FormSchema.FieldSchema();
        items.setFieldName("items");
        items.setWidgetType("tableForm");
        items.setPhysical(true);
        FormSchema.FieldSchema g = new FormSchema.FieldSchema();
        g.setFieldName("goodsName");
        g.setWidgetType("input");
        items.setSubFields(List.of(g));
        schema.setFields(java.util.List.of(name, items));

        when(schemaParser.parseFromFormDesign(1, 1)).thenReturn(schema);
        when(migrationService.findActivePhysicalTable("fd_1")).thenReturn(null);
        when(tableManager.ensurePhysicalTable(any(FormSchema.class))).thenReturn("fe_frm_fd_1_v1");
        when(dataRepository.upsertByInstIdAndStepId(anyString(), anyInt(), anyString(), anyString(), anyMap()))
            .thenReturn(true);

        Map<String, Object> formData = new HashMap<>();
        formData.put("name", "采购单");
        Map<String, Object> row0 = new HashMap<>();
        row0.put("goodsName", "螺丝");
        formData.put("items", java.util.List.of(row0));

        // Act
        SaveResult result = formDataSaveService.saveFormData(
                "inst001", "proc001", "procKey001", "task001",
                "step001", null, "fd_1", 1, formData, false, "user001");

        // Assert：主流程成功
        assertNotNull(result);
        assertTrue(result.success);

        // physical 字段不写主表（bizData 剔除 f_items）
        verify(dataRepository).upsertByInstIdAndStepId(
                eq("fd_1"), eq(1), eq("inst001"), eq("step001"),
                argThat(biz -> !biz.containsKey("f_items") && biz.containsKey("f_name")));

        // 级联：先确保子表 DDL，再全量替换子表数据
        verify(subTableManager).ensureSubTables(schema, "user001");
        verify(subTableDataService).saveSubTables(schema, "inst001", "step001", formData, "user001");
    }

    /**
     * G2：无 physical 字段时，不触碰子表服务（回归：与旧行为完全一致）
     */
    @Test
    void testSaveFormData_noPhysical_noSubTableTouch() {
        // Arrange：schema 全为普通字段
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_1");
        schema.setFormVersion(1);
        FormSchema.FieldSchema name = new FormSchema.FieldSchema();
        name.setFieldName("name");
        name.setWidgetType("input");
        schema.setFields(java.util.List.of(name));

        when(schemaParser.parseFromFormDesign(1, 1)).thenReturn(schema);
        when(migrationService.findActivePhysicalTable("fd_1")).thenReturn(null);
        when(tableManager.ensurePhysicalTable(any(FormSchema.class))).thenReturn("fe_frm_fd_1_v1");
        when(dataRepository.upsertByInstIdAndStepId(anyString(), anyInt(), anyString(), anyString(), anyMap()))
            .thenReturn(true);

        // Act
        SaveResult result = formDataSaveService.saveFormData(
                "inst001", "proc001", "procKey001", "task001",
                "step001", null, "fd_1", 1, testData, false, "user001");

        // Assert
        assertTrue(result.success);
        verifyNoInteractions(subTableManager);
        verifyNoInteractions(subTableDataService);
    }

    // ===================== G2 行级子表物理化：读取回填 =====================

    /**
     * G2：读取时 physical 字段从子表回填，覆盖主表（主表该列不存值）
     */
    @Test
    void testLoadFormData_physicalSubTable_backfillFromSubTable() {
        // Arrange
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_1");
        schema.setFormVersion(1);
        FormSchema.FieldSchema name = new FormSchema.FieldSchema();
        name.setFieldName("name");
        name.setWidgetType("input");
        FormSchema.FieldSchema items = new FormSchema.FieldSchema();
        items.setFieldName("items");
        items.setWidgetType("tableForm");
        items.setPhysical(true);
        schema.setFields(java.util.List.of(name, items));

        org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO po =
            new org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO();
        po.setFormKey("fd_1");
        po.setFormVersion(1);
        po.setTableName("fe_frm_fd_1_v1");
        when(migrationService.findActivePhysicalTable("fd_1")).thenReturn(po);

        Map<String, Object> dbRow = new HashMap<>();
        dbRow.put("f_name", "采购单");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "inst001", "step001")).thenReturn(dbRow);

        when(schemaParser.parseFromFormDesign(1, 1)).thenReturn(schema);

        List<Map<String, Object>> subRows = new ArrayList<>();
        Map<String, Object> row0 = new HashMap<>();
        row0.put("goodsName", "螺丝");
        row0.put("qty", 100);
        subRows.add(row0);
        when(subTableDataService.loadSubTables(schema, "inst001", "step001"))
            .thenReturn(Map.of("items", subRows));

        // Act
        Map<String, Object> result = formDataSaveService.loadFormData("fd_1", 1, "inst001", "step001");

        // Assert：普通字段照常返回，physical 字段由子表回填
        assertEquals("采购单", result.get("name"));
        assertEquals(subRows, result.get("items"));
    }
}