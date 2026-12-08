package org.flowengine.form.application.formdata;

import org.flowengine.form.application.formdata.FormDataSaveService.SaveResult;
import org.flowengine.form.domain.model.formdata.PhysicalTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 脱离流程的表单数据写入测试（批次 B4 / F4.4 F4.5 F4.6）
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>这些用例守住的核心不变量</b>：无流程上下文时，
 * <ol>
 *   <li>绝不能调用 {@code upsertByInstIdAndStepId} —— 它对空 instId 直接抛异常，
 *       独立场景会以「写物理业务表失败」告终，看起来像 DB 故障；</li>
 *   <li>inst_id / step_id / proc_id 必须保持 NULL，不能被空串占位 ——
 *       写成 "" 会让「这条数据属于哪个流程实例」变成"属于名为空的实例"，
 *       后续统计与数据权限过滤全错；</li>
 *   <li>tenant_id 必须写字符串 '000000'，写 0L 会触发 PG 类型错误。</li>
 * </ol>
 * 这三点都是"能编译、跑得通、但数据是错的"类型的问题，只能靠断言锁住。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class FormDataSaveServiceStandaloneTest {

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

    @Mock
    private FrmFieldRenameMapService renameMapService;

    @Mock
    private JdbcTemplateDdlExecutor ddlExecutor;

    @Mock
    private org.springframework.beans.factory.ObjectProvider<FormDataWriteGuard> writeGuard;

    @org.mockito.Spy
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    @InjectMocks
    private FormDataSaveService formDataSaveService;

    @BeforeEach
    void setUp() {
        // 未部署 workflow 钩子时 getIfAvailable() 返回 null，按原逻辑放行
        lenient().when(writeGuard.getIfAvailable()).thenReturn(null);
        // 不要 stub sanitizeFormKeyStatic：它是 static 方法，走真实实现即可
        //   （对 'fd_6' 是恒等映射）。用 when(tableManager.sanitizeFormKeyStatic(..))
        //   去 stub 静态方法会让 Mockito 抛 InvalidUseOfMatchers，
        //   报错信息还会指向不相干的用例，极难定位。
        lenient().when(tableManager.getTableName(anyString(), anyInt())).thenReturn("fe_frm_fd_6_v1");
        // 物理表已存在且版本匹配 ⇒ ensureTableForForm 走"表已存在"分支直接返回表名，
        // 不再要求能解析出 schema。用例聚焦"写什么"，不去模拟建表链路。
        PhysicalTable po = new org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO();
        po.setFormKey("fd_6");
        po.setFormVersion(1);
        po.setTableName("fe_frm_fd_6_v1");
        lenient().when(migrationService.findActivePhysicalTable(anyString())).thenReturn(po);
        // schema 解析返回空 ⇒ 不触发建表/子表级联
        lenient().when(schemaParser.parseFromFormDesign(anyInt(), anyInt())).thenReturn(null);
        lenient().when(dataRepository.upsertByBizKey(anyString(), anyInt(), anyString(), anyMap()))
            .thenReturn(true);
        // 流程场景（instId 非空）走这条路径；不 stub 会默认返回 false，
        // 表现为「UPSERT 影响 0 行」，看起来像写入失败其实只是 mock 没配
        lenient().when(dataRepository.upsertByInstIdAndStepId(anyString(), anyInt(),
                anyString(), anyString(), anyMap()))
            .thenReturn(true);
    }

    @Test
    @DisplayName("F4.6: saveStandalone 成功写入并回传 bizKey（独立场景定位依据）")
    void standaloneWritesAndReturnsBizKey() {
        SaveResult r = formDataSaveService.saveStandalone(
            "fd_6", 1, Map.of("F6h8msec5eenanc", "独立填报测试值"), false, "tester");

        assertTrue(r.success, "应写入成功，实际 error=" + r.error);
        assertEquals("fe_frm_fd_6_v1", r.tableName);
        assertNotNull(r.bizKey, "独立场景没有 instId，bizKey 是唯一定位依据，必须回传");
        assertTrue(r.bizKey.startsWith(BizKeyGenerator.STANDALONE_PREFIX));
        assertNull(r.instId, "独立场景不应有 instId");
    }

    @Test
    @DisplayName("F4.6: 走 upsertByBizKey，绝不碰 instId+stepId 路径")
    void standaloneUsesBizKeyPath() {
        formDataSaveService.saveStandalone("fd_6", 1, Map.of("Fabc", "v"), false, "tester");

        verify(dataRepository, never()).upsertByInstIdAndStepId(anyString(), anyInt(),
            anyString(), anyString(), anyMap());
        verify(dataRepository, times(1)).upsertByBizKey(eq("fd_6"), eq(1), anyString(), anyMap());
    }

    @Test
    @DisplayName("F4.6: 写入列不含 inst_id/step_id/proc_id，保持 NULL")
    void standaloneDoesNotWriteProcessColumns() {
        formDataSaveService.saveStandalone("fd_6", 1, Map.of("Fabc", "v"), false, "tester");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(dataRepository).upsertByBizKey(anyString(), anyInt(), anyString(), captor.capture());
        Map<String, Object> written = captor.getValue();

        // 写成空串与保持 NULL 是两回事：空串会让"属于哪个流程实例"变成"属于空实例"
        assertFalse(written.containsKey("inst_id"), "inst_id 必须缺省（DB 层为 NULL），实际=" + written.get("inst_id"));
        assertFalse(written.containsKey("step_id"), "step_id 必须缺省");
        assertFalse(written.containsKey("proc_id"), "proc_id 必须缺省");
        assertFalse(written.containsKey("proc_key"), "proc_key 必须缺省");
        assertFalse(written.containsKey("task_id"), "task_id 必须缺省");
    }

    @Test
    @DisplayName("F4.6: 业务字段加 f_ 前缀，tenant_id 用字符串占位")
    void standaloneFieldMappingAndTenantPlaceholder() {
        formDataSaveService.saveStandalone("fd_6", 1, Map.of("Fabc", "值"), false, "tester");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(dataRepository).upsertByBizKey(anyString(), anyInt(), anyString(), captor.capture());
        Map<String, Object> written = captor.getValue();

        assertEquals("值", written.get("f_Fabc"), "前端 field 名应映射为 f_<field> 列");
        // 动态表 tenant_id 是 VARCHAR(20)；写 0L 会报 invalid input syntax for type bigint。
        // 20261018 M-7 后取真实租户号（与实现同口径）；纯单测无 Spring 上下文时可能为 null，
        // 不变量是「只能是字符串或 null，绝不能是数值」
        Object tenantId = written.get("tenant_id");
        assertTrue(tenantId == null || tenantId instanceof String,
            "tenant_id 必须是字符串（或无上下文时的 null），实际=" + tenantId);
        assertEquals(org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault(), tenantId);
        assertEquals("submitted", written.get("data_status"));
        assertEquals((short) 0, written.get("del_flag"));
    }

    @Test
    @DisplayName("F4.6: 空提交（非 draft）被拒绝，不产生空行")
    void standaloneRejectsEmptySubmit() {
        SaveResult r = formDataSaveService.saveStandalone("fd_6", 1, new HashMap<>(), false, "tester");

        assertFalse(r.success);
        assertEquals("提交数据为空，拒绝写入", r.error);
        verify(dataRepository, never()).upsertByBizKey(anyString(), anyInt(), anyString(), anyMap());
    }

    @Test
    @DisplayName("F4.6: 空草稿（draft=true）允许写入占位行")
    void standaloneAllowsEmptyDraft() {
        SaveResult r = formDataSaveService.saveStandalone("fd_6", 1, new HashMap<>(), true, "tester");

        assertTrue(r.success, "空草稿应允许创建占位行");
        assertEquals("draft", lastWrittenMap().get("data_status"));
    }

    @Test
    @DisplayName("F4.6: formKey 为空直接失败，不触库")
    void standaloneRejectsBlankFormKey() {
        SaveResult r = formDataSaveService.saveStandalone(" ", 1, Map.of("Fabc", "v"), false, "tester");

        assertFalse(r.success);
        assertEquals("formKey 不能为空", r.error);
        verifyNoInteractions(dataRepository);
    }

    @Test
    @DisplayName("F4.4: saveFormData 无 instId 时改走 bizKey 路径（原先直接失败）")
    void saveFormDataWithoutInstIdFallsBackToBizKey() {
        SaveResult r = formDataSaveService.saveFormData(
            null, null, null, null,
            "Activity_step1", null,
            "fd_6", 1,
            Map.of("Fabc", "无流程上下文"), false, "tester");

        assertTrue(r.success, "无流程上下文也应写入成功，实际 error=" + r.error);
        verify(dataRepository, never()).upsertByInstIdAndStepId(anyString(), anyInt(),
            anyString(), anyString(), anyMap());
        verify(dataRepository, times(1)).upsertByBizKey(anyString(), anyInt(), anyString(), anyMap());
        assertNotNull(r.bizKey);
    }

    @Test
    @DisplayName("F4.4: saveFormData 有 instId 时仍走原双键路径（不回归）")
    void saveFormDataWithInstIdKeepsLegacyPath() {
        SaveResult r = formDataSaveService.saveFormData(
            "inst-1", "proc-1", "procKey", "task-1",
            "Activity_step1", null,
            "fd_6", 1,
            Map.of("Fabc", "v"), false, "tester");

        assertTrue(r.success, "流程场景不应受影响，实际 error=" + r.error);
        verify(dataRepository, times(1)).upsertByInstIdAndStepId(
            eq("fd_6"), eq(1), eq("inst-1"), eq("Activity_step1"), anyMap());
        verify(dataRepository, never()).upsertByBizKey(anyString(), anyInt(), anyString(), anyMap());
    }

    @Test
    @DisplayName("F4.4: 有 instId 时不写 biz_key（避免两套键互相打架）")
    void processPathDoesNotWriteBizKey() {
        // 流程场景的定位键仍是 (inst_id, step_id)；若同时写一个随机 biz_key，
        // 同一份数据就有了两个身份，跨版本对齐时不知道该认哪个
        formDataSaveService.saveFormData(
            "inst-1", null, null, null,
            "Activity_step1", null,
            "fd_6", 1, Map.of("Fabc", "v"), false, "tester");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(dataRepository).upsertByInstIdAndStepId(anyString(), anyInt(), anyString(), anyString(), captor.capture());
        assertFalse(captor.getValue().containsKey("biz_key"), "流程路径不应自动生成 biz_key");
    }

    /** 取最后一次 upsert 实际写入的 Map（供多条断言复用） */
    @SuppressWarnings("unchecked")
    private Map<String, Object> lastWrittenMap() {
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(dataRepository, atLeastOnce()).upsertByBizKey(anyString(), anyInt(), anyString(), captor.capture());
        return captor.getValue();
    }
}
