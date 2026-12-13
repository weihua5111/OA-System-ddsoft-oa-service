package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.flowengine.form.domain.model.formdata.FieldMeta;
import org.flowengine.form.domain.model.formdata.FieldRenameMap;
import org.flowengine.form.domain.model.formdata.PhysicalTable;
import org.flowengine.form.infrastructure.mapper.FrmFieldMetaMapper;
import org.flowengine.form.infrastructure.mapper.FrmFieldRenameMapMapper;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4（ADR-0006）F3 批端口契约测试：三个 formdata StorePort 适配器在签名纯化
 * （Wrapper 入参改语义化方法）后，下发给 Mapper 的 QueryWrapper 条件序列必须与
 * 纯化前 application 侧逐字一致（eq 顺序、orderBy、inSql 片段、null 全量口径）。
 *
 * <p>纯 Mockito，不连库不起 Spring。对照法：测试内构造「原 application 写法」的
 * 等价 QueryWrapper，比较 getSqlSegment 与参数值序列，等价即绿。
 */
@Tag("dev")
class StorePortContractTest {

    // ---------------- FieldMetaStorePort ----------------

    @Test
    @DisplayName("listByTableId 复刻 eq(table_id) 单条件序列")
    void fieldMeta_listByTableId_条件序列逐字等价() {
        FrmFieldMetaMapper mapper = mock(FrmFieldMetaMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(new FrmFieldMetaPO()));
        FieldMetaStorePortImpl port = new FieldMetaStorePortImpl(mapper);

        port.listByTableId(42L);

        assertWrapper(mapper, new QueryWrapper<FrmFieldMetaPO>().eq("table_id", 42L));
    }

    @Test
    @DisplayName("listByTableIdOrderByOrdinal 复刻 eq(table_id)→orderByAsc(ordinal)")
    void fieldMeta_listByTableIdOrderByOrdinal_条件序列逐字等价() {
        FrmFieldMetaMapper mapper = mock(FrmFieldMetaMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(new FrmFieldMetaPO()));
        FieldMetaStorePortImpl port = new FieldMetaStorePortImpl(mapper);

        List<FieldMeta> rows = port.listByTableIdOrderByOrdinal(7L);

        assertWrapper(mapper, new QueryWrapper<FrmFieldMetaPO>()
                .eq("table_id", 7L).orderByAsc("ordinal"));
        assertEquals(1, rows.size());
    }

    @Test
    @DisplayName("listByFieldNameAndTableIdInSubquery 复刻 eq(field_name)→inSql(table_id, 片段)")
    void fieldMeta_listByFieldNameAndTableIdInSubquery_条件序列逐字等价() {
        FrmFieldMetaMapper mapper = mock(FrmFieldMetaMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(new FrmFieldMetaPO()));
        FieldMetaStorePortImpl port = new FieldMetaStorePortImpl(mapper);
        String sub = "SELECT id FROM fe_frm_physical_table WHERE form_key = 'fd_1'";

        port.listByFieldNameAndTableIdInSubquery("Fnote", sub);

        assertWrapper(mapper, new QueryWrapper<FrmFieldMetaPO>()
                .eq("field_name", "Fnote").inSql("table_id", sub));
    }

    @Test
    @DisplayName("create 返回 PO 实例、insert 原样转调 mapper.insert(PO)")
    void fieldMeta_工厂与写入委托不变() {
        FrmFieldMetaMapper mapper = mock(FrmFieldMetaMapper.class);
        FieldMetaStorePortImpl port = new FieldMetaStorePortImpl(mapper);

        FieldMeta created = port.create();
        assertInstanceOf(FrmFieldMetaPO.class, created);

        when(mapper.insert(any(FrmFieldMetaPO.class))).thenReturn(1);
        assertEquals(1, port.insert(created));
        verify(mapper).insert((FrmFieldMetaPO) created);
    }

    // ---------------- FieldRenameMapStorePort ----------------

    @Test
    @DisplayName("listByFormKey 复刻 eq(form_key) 单条件序列")
    void renameMap_listByFormKey_条件序列逐字等价() {
        FrmFieldRenameMapMapper mapper = mock(FrmFieldRenameMapMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(new FrmFieldRenameMapPO()));
        FieldRenameMapStorePortImpl port = new FieldRenameMapStorePortImpl(mapper);

        List<FieldRenameMap> rows = port.listByFormKey("fd_1");

        assertWrapper(mapper, new QueryWrapper<FrmFieldRenameMapPO>().eq("form_key", "fd_1"));
        assertEquals(1, rows.size());
    }

    @Test
    @DisplayName("selectByFormKeyAndNewField 复刻 eq(form_key)→eq(new_field)")
    void renameMap_selectByFormKeyAndNewField_条件序列逐字等价() {
        FrmFieldRenameMapMapper mapper = mock(FrmFieldRenameMapMapper.class);
        FrmFieldRenameMapPO po = new FrmFieldRenameMapPO();
        when(mapper.selectOne(any())).thenReturn(po);
        FieldRenameMapStorePortImpl port = new FieldRenameMapStorePortImpl(mapper);

        FieldRenameMap hit = port.selectByFormKeyAndNewField("fd_1", "Fnew");

        assertWrapper(mapper, new QueryWrapper<FrmFieldRenameMapPO>()
                .eq("form_key", "fd_1").eq("new_field", "Fnew"));
        assertSame(po, hit);
    }

    @Test
    @DisplayName("deleteByFormKeyAndNewField 复刻 eq(form_key)→eq(new_field) 的 mapper.delete")
    void renameMap_deleteByFormKeyAndNewField_条件序列逐字等价() {
        FrmFieldRenameMapMapper mapper = mock(FrmFieldRenameMapMapper.class);
        when(mapper.delete(any())).thenReturn(1);
        FieldRenameMapStorePortImpl port = new FieldRenameMapStorePortImpl(mapper);

        assertEquals(1, port.deleteByFormKeyAndNewField("fd_1", "Fnew"));

        ArgumentCaptor<Wrapper<FrmFieldRenameMapPO>> captor = wrapperCaptor();
        verify(mapper).delete(captor.capture());
        assertSameSegment(captor.getValue(),
                new QueryWrapper<FrmFieldRenameMapPO>()
                        .eq("form_key", "fd_1").eq("new_field", "Fnew"));
    }

    // ---------------- PhysicalTableStorePort ----------------

    @Test
    @DisplayName("selectByFormKeyAndVersion 复刻 eq(form_key)→eq(form_version)（与既有 XML 口径并存不互改）")
    void physicalTable_selectByFormKeyAndVersion_条件序列逐字等价() {
        FrmPhysicalTableMapper mapper = mock(FrmPhysicalTableMapper.class);
        when(mapper.selectOne(any())).thenReturn(null);
        PhysicalTableStorePortImpl port = new PhysicalTableStorePortImpl(mapper);

        assertNull(port.selectByFormKeyAndVersion("fd_1", 3));

        assertWrapper(mapper, new QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", "fd_1").eq("form_version", 3));
    }

    @Test
    @DisplayName("selectByTableName 复刻 eq(table_name) 单条件序列")
    void physicalTable_selectByTableName_条件序列逐字等价() {
        FrmPhysicalTableMapper mapper = mock(FrmPhysicalTableMapper.class);
        when(mapper.selectOne(any())).thenReturn(new FrmPhysicalTablePO());
        PhysicalTableStorePortImpl port = new PhysicalTableStorePortImpl(mapper);

        PhysicalTable hit = port.selectByTableName("fe_frm_1");

        assertWrapper(mapper, new QueryWrapper<FrmPhysicalTablePO>().eq("table_name", "fe_frm_1"));
        assertTrue(hit instanceof FrmPhysicalTablePO);
    }

    @Test
    @DisplayName("selectAll 维持原 selectList(null) 全量口径（null wrapper 原样下发）")
    void physicalTable_selectAll_维持null全量口径() {
        FrmPhysicalTableMapper mapper = mock(FrmPhysicalTableMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of());
        PhysicalTableStorePortImpl port = new PhysicalTableStorePortImpl(mapper);

        List<PhysicalTable> rows = port.selectAll();

        ArgumentCaptor<Wrapper<FrmPhysicalTablePO>> captor = wrapperCaptor();
        verify(mapper).selectList(captor.capture());
        assertNull(captor.getValue(), "原调用方就是传 null wrapper，纯化后仍必须是 null");
        assertEquals(0, rows.size());
    }

    @Test
    @DisplayName("listOrderByCreatedTimeDesc 复刻 orderByDesc(created_time)（无 where 条件）")
    void physicalTable_listOrderByCreatedTimeDesc_条件序列逐字等价() {
        FrmPhysicalTableMapper mapper = mock(FrmPhysicalTableMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(new FrmPhysicalTablePO()));
        PhysicalTableStorePortImpl port = new PhysicalTableStorePortImpl(mapper);

        port.listOrderByCreatedTimeDesc();

        assertWrapper(mapper, new QueryWrapper<FrmPhysicalTablePO>().orderByDesc("created_time"));
    }

    @Test
    @DisplayName("listByFormKeyOrderByVersionDesc 复刻 eq(form_key)→orderByDesc(form_version)")
    void physicalTable_listByFormKeyOrderByVersionDesc_条件序列逐字等价() {
        FrmPhysicalTableMapper mapper = mock(FrmPhysicalTableMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of());
        PhysicalTableStorePortImpl port = new PhysicalTableStorePortImpl(mapper);

        port.listByFormKeyOrderByVersionDesc("fd_1");

        assertWrapper(mapper, new QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", "fd_1").orderByDesc("form_version"));
    }

    // ---------------- 断言工具 ----------------

    @SuppressWarnings("unchecked")
    private static <T> ArgumentCaptor<Wrapper<T>> wrapperCaptor() {
        return ArgumentCaptor.forClass(Wrapper.class);
    }

    /** 捕获 mapper.selectList/selectOne 的 wrapper 并与「原 application 写法」等价对照。 */
    private static void assertWrapper(
            com.baomidou.mybatisplus.core.mapper.BaseMapper<?> mapper,
            QueryWrapper<?> expected) {
        ArgumentCaptor<Wrapper<Object>> captor = wrapperCaptor();
        try {
            try {
                verify((com.baomidou.mybatisplus.core.mapper.BaseMapper<Object>) mapper)
                        .selectList(captor.capture());
            } catch (AssertionError selectListNotUsed) {
                verify((com.baomidou.mybatisplus.core.mapper.BaseMapper<Object>) mapper)
                        .selectOne(captor.capture());
            }
        } catch (AssertionError both) {
            throw new AssertionError("适配器未向 mapper 下发 selectList/selectOne", both);
        }
        assertSameSegment(captor.getValue(), expected);
    }

    /** 比较 SQL 片段与参数值序列：条件表达式、顺序、绑定值三者都必须逐字一致。 */
    private static void assertSameSegment(Wrapper<?> actual, QueryWrapper<?> expected) {
        QueryWrapper<?> actualQuery = assertInstanceOf(QueryWrapper.class, actual);
        assertEquals(expected.getSqlSegment(), actualQuery.getSqlSegment(),
                "QueryWrapper 条件/排序片段不一致");
        assertEquals(paramValues(expected), paramValues(actualQuery),
                "QueryWrapper 绑定参数值序列不一致");
    }

    private static List<Object> paramValues(QueryWrapper<?> wrapper) {
        List<Object> values = new ArrayList<>();
        for (Map.Entry<String, Object> e : wrapper.getParamNameValuePairs().entrySet()) {
            values.add(e.getValue());
        }
        return values;
    }
}
