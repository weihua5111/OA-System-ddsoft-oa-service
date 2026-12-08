package org.flowengine.form.application.formdata;

import org.flowengine.form.domain.model.formdata.PhysicalTable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * F5.3 同名字段关联 —— 读路径接线测试。
 *
 * <p><b>守护的不变式</b>：用户删掉「备注」(Fabc) 又新建「备注」(Fxyz)，
 * 若建立关联，新组件必须读到 {@code f_Fabc} 里的历史值。
 * 没接线时 {@code loadFormData} 是「剥 {@code f_} 前缀后 key 即 field 名」的直读逻辑，
 * 于是新字段去找 {@code f_Fxyz} —— 该列不存在 ⇒ 历史值静默消失，
 * 表现为「表单数据被清空」，且不报任何错。</p>
 *
 * <p>为什么这类问题必须靠单测：它不抛异常、不打 error，只让值变空，
 * 读代码和点页面都可能归因成「数据库没数据」。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class FormDataSaveServiceFieldRenameWiringTest {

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

    @InjectMocks
    private FormDataSaveService service;

    private void givenPhysicalTable() {
        PhysicalTable po = new org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO();
        po.setTableName("fe_frm_fd_1_v1");
        po.setFormVersion(1);
        when(migrationService.findActivePhysicalTable("fd_1")).thenReturn(po);
        when(renameMapService.loadRenameMappings("fd_1")).thenReturn(Map.of());
        when(subTableDataService.loadSubTables(any(), anyString(), anyString())).thenReturn(Map.of());
    }

    @Test
    @DisplayName("有映射时，新字段 Fxyz 读到旧列 f_Fabc 的历史值")
    void mappedField_readsLegacyColumnValue() {
        givenPhysicalTable();
        when(renameMapService.loadRenameMappings("fd_1")).thenReturn(Map.of("Fxyz", "Fabc"));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fabc", "去年填的备注");
        raw.put("inst_id", "I1");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertEquals("去年填的备注", result.get("Fxyz"),
                "Fxyz 关联到 Fabc，应读到旧列历史值；读不到等于数据被静默清空");
    }

    @Test
    @DisplayName("无映射时按 f_ 前缀直读，行为不变")
    void noMapping_readsOwnColumn() {
        givenPhysicalTable();

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fabc", "原值");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertEquals("原值", result.get("Fabc"));
    }

    @Test
    @DisplayName("多条映射各行生效，互不串行")
    void multipleMappings_eachApplied() {
        givenPhysicalTable();
        when(renameMapService.loadRenameMappings("fd_1"))
                .thenReturn(new HashMap<>(Map.of("FnewA", "FoldA", "FnewB", "FoldB")));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_FoldA", "A的值");
        raw.put("f_FoldB", "B的值");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertEquals("A的值", result.get("FnewA"));
        assertEquals("B的值", result.get("FnewB"));
    }

    @Test
    @DisplayName("映射表读取异常时降级为直读，表单仍能打开")
    void mappingLoadFailure_degradesToDirectRead() {
        // FrmFieldRenameMapService 内部已把异常降级为空 map；
        // 这里守的是「即使它抛了，读路径也不能让整页表单打不开」
        PhysicalTable po = new org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO();
        po.setTableName("fe_frm_fd_1_v1");
        po.setFormVersion(1);
        when(migrationService.findActivePhysicalTable("fd_1")).thenReturn(po);
        when(renameMapService.loadRenameMappings("fd_1"))
                .thenThrow(new RuntimeException("映射表读不到"));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fabc", "原值");
        when(dataRepository.findByInstIdAndStepId(anyString(), anyInt(), anyString(), anyString())).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertEquals("原值", result.get("Fabc"),
                "映射不可用时应降级为直读，而不是抛异常让表单打不开");
    }

    @Test
    @DisplayName("映射只影响取值来源，不影响返回 key 的 f_ 前缀剥离规则")
    void mapping_doesNotBreakPrefixStripping() {
        givenPhysicalTable();
        when(renameMapService.loadRenameMappings("fd_1")).thenReturn(Map.of("Fxyz", "Fabc"));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fabc", "值");
        raw.put("starter", "系统列不该出现");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertTrue(result.containsKey("Fxyz"));
        assertFalse(result.containsKey("starter"), "系统列仍须被剥掉");
        assertFalse(result.containsKey("Fabc"), "旧字段名不应作为独立 key 暴露给前端");
    }

    @Test
    @DisplayName("新列已存在（保存内容时自动 ADD COLUMN，值全空）时，仍必须读到旧列历史值")
    void mappedField_newColumnAlreadyExists_stillReadsLegacyValue() {
        // 这是 A9 端到端实测暴露的真实场景（20261014）：
        //   保存表单内容时 ensurePhysicalTableAsync 会为新组件自动 ADD COLUMN，
        //   于是物理行里 f_Fxyz 与 f_Fabc "两列并存"，f_Fxyz 为 NULL。
        //   旧实现用 !row.containsKey("f_"+Fxyz) 判断，在此场景恒为 false ⇒ 映射被静默跳过，
        //   用户点了关联页面依然空白且无任何报错。
        //   ⇒ 映射的语义就是「该字段展示历史值」，必须优先于新组件自己的空列。
        givenPhysicalTable();
        when(renameMapService.loadRenameMappings("fd_1")).thenReturn(Map.of("Fxyz", "Fabc"));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fabc", "去年填的备注");
        raw.put("f_Fxyz", null);
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertEquals("去年填的备注", result.get("Fxyz"),
                "新列存在但为空，必须以历史列取值为准；否则关联功能在真实库结构下永远不生效");
    }

    @Test
    @DisplayName("新列已有自己的值时不被旧列覆盖（关联后新写入的数据仍可见）")
    void mappedField_newColumnHasValue_prefersNewValue() {
        givenPhysicalTable();
        when(renameMapService.loadRenameMappings("fd_1")).thenReturn(Map.of("Fxyz", "Fabc"));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fabc", "去年填的备注");
        raw.put("f_Fxyz", "关联后新填的值");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        assertEquals("关联后新填的值", result.get("Fxyz"),
                "新列有值时不能被旧列覆盖，否则用户关联后新填的内容会显示不出来");
    }

    @Test
    @DisplayName("映射目标列不存在时不报错，按空值返回（表结构与映射表不一致的兜底）")
    void mappedColumnMissing_returnsNullNotThrow() {
        givenPhysicalTable();
        when(renameMapService.loadRenameMappings("fd_1")).thenReturn(Map.of("Fxyz", "Fold"));

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("f_Fother", "别的字段");
        when(dataRepository.findByInstIdAndStepId("fd_1", 1, "I1", "S1")).thenReturn(raw);

        Map<String, Object> result = service.loadFormData("fd_1", 1, "I1", "S1");

        // 关键不是"有值"，而是"不抛异常" —— 抛异常会让整个表单打不开。
        // 注意列名 f_Fother 剥掉前缀后是 "Fother"（F 是字段名的一部分，不小写）。
        assertEquals("别的字段", result.get("Fother"));
    }
}
