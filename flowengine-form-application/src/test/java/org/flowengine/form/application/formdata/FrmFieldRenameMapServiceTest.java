package org.flowengine.form.application.formdata;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.domain.repository.formdata.FieldMetaStorePort;
import org.flowengine.form.domain.repository.formdata.FieldRenameMapStorePort;
import org.flowengine.form.domain.model.formdata.FieldMeta;
import org.flowengine.form.domain.model.formdata.FieldRenameMap;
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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字段关联映射测试（批次 B5 / F5.3 F5.4）
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>读路径 3 用例</b>（需求要求）：无映射用新名 / 有映射用旧名 / 多条映射各行生效。
 * <b>写路径</b>：三项校验 + 自关联防护。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@MockitoSettings(strictness = Strictness.LENIENT)
class FrmFieldRenameMapServiceTest {

    @Mock
    private FieldRenameMapStorePort renameMapStore;

    @Mock
    private FieldMetaStorePort fieldMetaStore;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private FrmFieldRenameMapService service;

    @org.junit.jupiter.api.BeforeEach
    void stubFactory() {
        when(renameMapStore.create()).thenAnswer(inv ->
            new org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO());
    }

    private FieldMeta meta(String fieldName, String dbColumn, String lifecycle) {
        FieldMeta po = new org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO();
        po.setFieldName(fieldName);
        po.setDbColumn(dbColumn);
        po.setLifecycle(lifecycle);
        po.setTableId(1L);
        return po;
    }

    // ===================== F5.3 读路径 =====================

    @Test
    @DisplayName("用例1：无映射时用新字段自己的列")
    void noMappingUsesOwnColumn() {
        List<FieldMeta> metas = List.of(meta("Fnew", "f_Fnew", "ACTIVE"));
        String col = service.resolveDbColumn(metas, Map.of(), "Fnew");
        assertEquals("f_Fnew", col);
    }

    @Test
    @DisplayName("用例2：有映射时用旧字段的列（历史值立即可见）")
    void mappingUsesOldColumn() {
        List<FieldMeta> metas = List.of(
            meta("Fnew", "f_Fnew", "ACTIVE"),
            meta("Fold", "f_Fold", "RETIRED"));
        // 这就是整个 B5 的价值：新组件 Fnew 读到的是 f_Fold 的历史值
        String col = service.resolveDbColumn(metas, Map.of("Fnew", "Fold"), "Fnew");
        assertEquals("f_Fold", col);
    }

    @Test
    @DisplayName("用例3：多条映射各行独立生效，互不串行")
    void multipleMappingsIndependent() {
        List<FieldMeta> metas = List.of(
            meta("Fnew1", "f_Fnew1", "ACTIVE"),
            meta("Fold1", "f_Fold1", "RETIRED"),
            meta("Fnew2", "f_Fnew2", "ACTIVE"),
            meta("Fold2", "f_Fold2", "RETIRED"));
        Map<String, String> mappings = Map.of("Fnew1", "Fold1", "Fnew2", "Fold2");

        assertEquals("f_Fold1", service.resolveDbColumn(metas, mappings, "Fnew1"));
        assertEquals("f_Fold2", service.resolveDbColumn(metas, mappings, "Fnew2"));
    }

    @Test
    @DisplayName("元数据缺失时按 f_ 前缀推断，不返回 null")
    void infersWhenNoMetadata() {
        String col = service.resolveDbColumn(List.of(), Map.of(), "Fnew");
        assertEquals("f_Fnew", col, "不能返回 null：读取路径会拼出裸 NULL 列名导致 SQL 报错");
    }

    @Test
    @DisplayName("loadRenameMappings 读失败时降级为空 Map（表单仍能打开）")
    void loadDegradesGracefully() {
        when(renameMapStore.listByFormKey(any())).thenThrow(new RuntimeException("表不存在"));
        // 降级方向必须是"无映射"：多显示一个空字段好过整页打不开
        assertTrue(service.loadRenameMappings("fd_1").isEmpty());
    }

    @Test
    @DisplayName("loadRenameMappings 正常返回 new→old 映射")
    void loadReturnsMappings() {
        FieldRenameMap po = new org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO();
        po.setNewField("Fnew");
        po.setOldField("Fold");
        when(renameMapStore.listByFormKey(any())).thenReturn(List.of(po));
        assertEquals(Map.of("Fnew", "Fold"), service.loadRenameMappings("fd_1"));
    }

    // ===================== F5.4 写路径三项校验 =====================

    @Test
    @DisplayName("校验1：newField 不存在则拒绝")
    void rejectsUnknownNewField() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any())).thenReturn(List.of());
        ServiceException e = assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_1", "Fnew", "Fold", 1, "alice"));
        assertTrue(e.getMessage().contains("新字段不存在"));
        verify(renameMapStore, never()).insert(any(FieldRenameMap.class));
    }

    @Test
    @DisplayName("校验1：newField 存在但非 ACTIVE 则拒绝")
    void rejectsNonActiveNewField() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any()))
            .thenReturn(List.of(meta("Fnew", "f_Fnew", "RETIRED")));
        ServiceException e = assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_1", "Fnew", "Fold", 1, "alice"));
        assertTrue(e.getMessage().contains("ACTIVE"));
    }

    @Test
    @DisplayName("校验2：oldField 不存在则拒绝")
    void rejectsUnknownOldField() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any()))
            .thenReturn(List.of(meta("Fnew", "f_Fnew", "ACTIVE")))
            .thenReturn(List.of());
        ServiceException e = assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_1", "Fnew", "Fold", 1, "alice"));
        assertTrue(e.getMessage().contains("历史字段不存在"));
    }

    @Test
    @DisplayName("校验2：oldField 存在但非 RETIRED 则拒绝（不能关联活跃字段）")
    void rejectsNonRetiredOldField() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any()))
            .thenReturn(List.of(meta("Fnew", "f_Fnew", "ACTIVE")))
            .thenReturn(List.of(meta("Fold", "f_Fold", "ACTIVE")));
        ServiceException e = assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_1", "Fnew", "Fold", 1, "alice"));
        assertTrue(e.getMessage().contains("RETIRED"));
    }

    @Test
    @DisplayName("校验3：同一 newField 已有映射则拒绝（给友好错误而非 500）")
    void rejectsDuplicateMapping() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any()))
            .thenReturn(List.of(meta("Fnew", "f_Fnew", "ACTIVE")))
            .thenReturn(List.of(meta("Fold", "f_Fold", "RETIRED")));
        FieldRenameMap existing = new org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO();
        existing.setId(9L);
        when(renameMapStore.selectByFormKeyAndNewField(any(), any())).thenReturn(existing);

        ServiceException e = assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_1", "Fnew", "Fold", 1, "alice"));
        // 不能让 DuplicateKeyException 冒泡：用户看到的是 500 + SQL 片段，不知道该改什么
        assertTrue(e.getMessage().contains("先删除"));
    }

    @Test
    @DisplayName("自关联被拒绝（否则同一列被当成两个字段读）")
    void rejectsSelfMapping() {
        ServiceException e = assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_1", "Fsame", "Fsame", 1, "alice"));
        assertTrue(e.getMessage().contains("自身"));
    }

    @Test
    @DisplayName("正常路径：校验通过后落库，冗余快照旧列名")
    void savesMappingSuccessfully() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any()))
            .thenReturn(List.of(meta("Fnew", "f_Fnew", "ACTIVE")))
            .thenReturn(List.of(meta("Fold", "f_Fold", "RETIRED")));
        when(renameMapStore.selectByFormKeyAndNewField(any(), any())).thenReturn(null);
        when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), anyLong()))
            .thenReturn(List.of(2));

        FieldRenameMap saved = service.saveMapping("fd_1", "Fnew", "Fold", null, "alice");

        assertEquals("fd_1", saved.getFormKey());
        assertEquals("Fnew", saved.getNewField());
        assertEquals("Fold", saved.getOldField());
        assertEquals("f_Fold", saved.getOldDbColumn(), "冗余快照历史列名");
        assertEquals(2, saved.getOldVersion(), "未传版本时应从 table_id 反查");
        // 20261018 M-7 后取真实租户号，与实现同口径（纯单测无 Spring 上下文时可能为 null）
        assertEquals(org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault(), saved.getTenantId());
        verify(renameMapStore).insert(any(FieldRenameMap.class));
    }

    @Test
    @DisplayName("反查版本失败时退回 v1，不阻断保存")
    void versionFallbackDoesNotBlockSave() {
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any()))
            .thenReturn(List.of(meta("Fnew", "f_Fnew", "ACTIVE")))
            .thenReturn(List.of(meta("Fold", "f_Fold", "RETIRED")));
        when(renameMapStore.selectByFormKeyAndNewField(any(), any())).thenReturn(null);
        when(jdbcTemplate.queryForList(anyString(), eq(Integer.class), anyLong()))
            .thenThrow(new RuntimeException("查询失败"));

        FieldRenameMap saved = service.saveMapping("fd_1", "Fnew", "Fold", null, "alice");
        assertEquals(1, saved.getOldVersion());
    }

    @Test
    @DisplayName("删除映射：存在时返回 true，不存在时返回 false")
    void deleteMapping() {
        when(renameMapStore.deleteByFormKeyAndNewField(any(), any())).thenReturn(1);
        assertTrue(service.deleteMapping("fd_1", "Fnew"));
        when(renameMapStore.deleteByFormKeyAndNewField(any(), any())).thenReturn(0);
        assertFalse(service.deleteMapping("fd_1", "Fnew"));
    }

    @Test
    @DisplayName("删除映射参数为空时抛 ServiceException")
    void deleteRejectsBlankArgs() {
        assertThrows(ServiceException.class, () -> service.deleteMapping(" ", "Fnew"));
        assertThrows(ServiceException.class, () -> service.deleteMapping("fd_1", null));
    }

    @Test
    @DisplayName("formKey 含单引号时被转义，不构成 SQL 注入")
    void escapesSqlLiteral() {
        // formKey 走 inSql 字符串拼接，必须转义；否则 ' OR '1'='1 可读全表元数据
        when(fieldMetaStore.listByFieldNameAndTableIdInSubquery(any(), any())).thenReturn(List.of());
        assertThrows(ServiceException.class,
            () -> service.saveMapping("fd_' OR '1'='1", "Fnew", "Fold", 1, "alice"));
    }
}
