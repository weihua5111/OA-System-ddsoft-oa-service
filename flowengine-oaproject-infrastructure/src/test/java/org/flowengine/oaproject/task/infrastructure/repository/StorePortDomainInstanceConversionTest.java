package org.flowengine.oaproject.task.infrastructure.repository;

import org.flowengine.oaproject.task.domain.model.CollabTag;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomation;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.model.CollabTaskSet;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTagPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFieldDefPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFormPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSetPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskStatusConfigPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskViewPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTagMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAutomationMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFieldDefMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFormMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSetMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskStatusConfigMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskViewMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 适配器「非 PO 领域实例 → PO」转换契约测试（M3 oaproject 7→0 配套）。
 *
 * <p>api 层 @RequestBody 改绑 DTO（实现 domain 接口）后，落库转换由适配器承担。
 * 本测试锁住：① 非 PO 实例 insert/updateById 全字段拷贝无丢失；② insert 自增主键
 * 回填调用方实例（save* 返回 getId() 语义不变）；③ PO 实例直通保持同一实例
 * （既有调用路径行为零变化）；④ updateById 不回写主键。
 */
@Tag("dev")
@DisplayName("任务配置适配器领域实例转换契约")
class StorePortDomainInstanceConversionTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 12, 10, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 13, 11, 0, 0);

    // ==================== 自定义字段 ====================

    private static CollabTaskFieldDef fieldDefStub() {
        CollabTaskFieldDef e = mock(CollabTaskFieldDef.class);
        when(e.getId()).thenReturn(11L);
        when(e.getProjectId()).thenReturn(22L);
        when(e.getFieldKey()).thenReturn("amount");
        when(e.getFieldName()).thenReturn("金额");
        when(e.getFieldType()).thenReturn("number");
        when(e.getRequired()).thenReturn(1);
        when(e.getSortOrder()).thenReturn(3);
        when(e.getEnabled()).thenReturn(1);
        when(e.getOptions()).thenReturn("[\"A\"]");
        when(e.getCreateBy()).thenReturn(44L);
        when(e.getCreateTime()).thenReturn(T1);
        when(e.getUpdateBy()).thenReturn(55L);
        when(e.getUpdateTime()).thenReturn(T2);
        when(e.getDelFlag()).thenReturn(0);
        when(e.getTenantId()).thenReturn("000000");
        return e;
    }

    private static void assertFieldDefPo(CollabTaskFieldDefPO po, long expectedId) {
        assertEquals(expectedId, po.getId());
        assertEquals(22L, po.getProjectId());
        assertEquals("amount", po.getFieldKey());
        assertEquals("金额", po.getFieldName());
        assertEquals("number", po.getFieldType());
        assertEquals(1, po.getRequired());
        assertEquals(3, po.getSortOrder());
        assertEquals(1, po.getEnabled());
        assertEquals("[\"A\"]", po.getOptions());
        assertEquals(44L, po.getCreateBy());
        assertEquals(T1, po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(T2, po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("字段定义：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 字段定义insert转换与主键回填() {
        CollabTaskFieldDefMapper mapper = mock(CollabTaskFieldDefMapper.class);
        CollabTaskFieldDefStorePortImpl adapter = new CollabTaskFieldDefStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTaskFieldDefPO.class))).thenAnswer(inv -> {
            CollabTaskFieldDefPO p = inv.getArgument(0, CollabTaskFieldDefPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTaskFieldDef entity = fieldDefStub();
        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTaskFieldDefPO> cap = ArgumentCaptor.forClass(CollabTaskFieldDefPO.class);
        verify(mapper).insert(cap.capture());
        assertEquals(11L, idAtInsert.get());
        assertEquals(99L, cap.getValue().getId());
        assertFieldDefPo(cap.getValue(), 99L);
        verify(entity).setId(99L);

        CollabTaskFieldDefPO po = new CollabTaskFieldDefPO();
        adapter.insert(po);
        verify(mapper).insert(same(po));
    }

    @Test
    @DisplayName("字段定义：updateById 非 PO 全字段拷贝不回写主键，PO 直通同一实例")
    void 字段定义updateById转换() {
        CollabTaskFieldDefMapper mapper = mock(CollabTaskFieldDefMapper.class);
        CollabTaskFieldDefStorePortImpl adapter = new CollabTaskFieldDefStorePortImpl(mapper);
        when(mapper.updateById(any(CollabTaskFieldDefPO.class))).thenReturn(1);
        CollabTaskFieldDef entity = fieldDefStub();
        assertEquals(1, adapter.updateById(entity));
        ArgumentCaptor<CollabTaskFieldDefPO> cap = ArgumentCaptor.forClass(CollabTaskFieldDefPO.class);
        verify(mapper).updateById(cap.capture());
        assertFieldDefPo(cap.getValue(), 11L);
        verify(entity, never()).setId(any());

        CollabTaskFieldDefPO po = new CollabTaskFieldDefPO();
        adapter.updateById(po);
        verify(mapper).updateById(same(po));
    }

    // ==================== 状态工作流 ====================

    @Test
    @DisplayName("状态配置：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 状态配置insert转换与主键回填() {
        CollabTaskStatusConfigMapper mapper = mock(CollabTaskStatusConfigMapper.class);
        CollabTaskStatusConfigStorePortImpl adapter = new CollabTaskStatusConfigStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTaskStatusConfigPO.class))).thenAnswer(inv -> {
            CollabTaskStatusConfigPO p = inv.getArgument(0, CollabTaskStatusConfigPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTaskStatusConfig entity = mock(CollabTaskStatusConfig.class);
        when(entity.getId()).thenReturn(1L);
        when(entity.getProjectId()).thenReturn(22L);
        when(entity.getStatusCode()).thenReturn(2);
        when(entity.getStatusName()).thenReturn("进行中");
        when(entity.getSortOrder()).thenReturn(1);
        when(entity.getTransitions()).thenReturn("3,4");
        when(entity.getEnabled()).thenReturn(1);
        when(entity.getCreateBy()).thenReturn(44L);
        when(entity.getCreateTime()).thenReturn(T1);
        when(entity.getUpdateBy()).thenReturn(55L);
        when(entity.getUpdateTime()).thenReturn(T2);
        when(entity.getDelFlag()).thenReturn(0);
        when(entity.getTenantId()).thenReturn("000000");

        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTaskStatusConfigPO> cap = ArgumentCaptor.forClass(CollabTaskStatusConfigPO.class);
        verify(mapper).insert(cap.capture());
        CollabTaskStatusConfigPO po = cap.getValue();
        assertEquals(1L, idAtInsert.get());
        assertEquals(99L, po.getId());
        assertEquals(22L, po.getProjectId());
        assertEquals(2, po.getStatusCode());
        assertEquals("进行中", po.getStatusName());
        assertEquals(1, po.getSortOrder());
        assertEquals("3,4", po.getTransitions());
        assertEquals(1, po.getEnabled());
        assertEquals(44L, po.getCreateBy());
        assertEquals(T1, po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(T2, po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
        verify(entity).setId(99L);

        CollabTaskStatusConfigPO direct = new CollabTaskStatusConfigPO();
        adapter.insert(direct);
        verify(mapper).insert(same(direct));
    }

    // ==================== 标签 ====================

    private static CollabTag tagStub() {
        CollabTag e = mock(CollabTag.class);
        when(e.getId()).thenReturn(1L);
        when(e.getName()).thenReturn("紧急");
        when(e.getColor()).thenReturn("#ff0000");
        when(e.getUseCount()).thenReturn(3);
        when(e.getCreateBy()).thenReturn(44L);
        when(e.getCreateTime()).thenReturn(T1);
        when(e.getDelFlag()).thenReturn(0);
        when(e.getTenantId()).thenReturn("000000");
        return e;
    }

    private static void assertTagPo(CollabTagPO po, long expectedId) {
        assertEquals(expectedId, po.getId());
        assertEquals("紧急", po.getName());
        assertEquals("#ff0000", po.getColor());
        assertEquals(3, po.getUseCount());
        assertEquals(44L, po.getCreateBy());
        assertEquals(T1, po.getCreateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("标签：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 标签insert转换与主键回填() {
        CollabTagMapper mapper = mock(CollabTagMapper.class);
        CollabTagStorePortImpl adapter = new CollabTagStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTagPO.class))).thenAnswer(inv -> {
            CollabTagPO p = inv.getArgument(0, CollabTagPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTag entity = tagStub();
        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTagPO> cap = ArgumentCaptor.forClass(CollabTagPO.class);
        verify(mapper).insert(cap.capture());
        assertEquals(1L, idAtInsert.get());
        assertEquals(99L, cap.getValue().getId());
        assertTagPo(cap.getValue(), 99L);
        verify(entity).setId(99L);

        CollabTagPO po = new CollabTagPO();
        adapter.insert(po);
        verify(mapper).insert(same(po));
    }

    @Test
    @DisplayName("标签：updateById 非 PO 全字段拷贝不回写主键，PO 直通同一实例")
    void 标签updateById转换() {
        CollabTagMapper mapper = mock(CollabTagMapper.class);
        CollabTagStorePortImpl adapter = new CollabTagStorePortImpl(mapper);
        when(mapper.updateById(any(CollabTagPO.class))).thenReturn(1);
        CollabTag entity = tagStub();
        assertEquals(1, adapter.updateById(entity));
        ArgumentCaptor<CollabTagPO> cap = ArgumentCaptor.forClass(CollabTagPO.class);
        verify(mapper).updateById(cap.capture());
        assertTagPo(cap.getValue(), 1L);
        verify(entity, never()).setId(any());

        CollabTagPO po = new CollabTagPO();
        adapter.updateById(po);
        verify(mapper).updateById(same(po));
    }

    // ==================== 任务集 ====================

    private static CollabTaskSet setStub() {
        CollabTaskSet e = mock(CollabTaskSet.class);
        when(e.getId()).thenReturn(1L);
        when(e.getProjectId()).thenReturn(22L);
        when(e.getName()).thenReturn("一期清单");
        when(e.getSortOrder()).thenReturn(2);
        when(e.getCreateBy()).thenReturn(44L);
        when(e.getCreateTime()).thenReturn(T1);
        when(e.getUpdateBy()).thenReturn(55L);
        when(e.getUpdateTime()).thenReturn(T2);
        when(e.getDelFlag()).thenReturn(0);
        when(e.getTenantId()).thenReturn("000000");
        return e;
    }

    private static void assertSetPo(CollabTaskSetPO po, long expectedId) {
        assertEquals(expectedId, po.getId());
        assertEquals(22L, po.getProjectId());
        assertEquals("一期清单", po.getName());
        assertEquals(2, po.getSortOrder());
        assertEquals(44L, po.getCreateBy());
        assertEquals(T1, po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(T2, po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("任务集：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 任务集insert转换与主键回填() {
        CollabTaskSetMapper mapper = mock(CollabTaskSetMapper.class);
        CollabTaskSetStorePortImpl adapter = new CollabTaskSetStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTaskSetPO.class))).thenAnswer(inv -> {
            CollabTaskSetPO p = inv.getArgument(0, CollabTaskSetPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTaskSet entity = setStub();
        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTaskSetPO> cap = ArgumentCaptor.forClass(CollabTaskSetPO.class);
        verify(mapper).insert(cap.capture());
        assertEquals(1L, idAtInsert.get());
        assertEquals(99L, cap.getValue().getId());
        assertSetPo(cap.getValue(), 99L);
        verify(entity).setId(99L);

        CollabTaskSetPO po = new CollabTaskSetPO();
        adapter.insert(po);
        verify(mapper).insert(same(po));
    }

    @Test
    @DisplayName("任务集：updateById 非 PO 全字段拷贝不回写主键，PO 直通同一实例")
    void 任务集updateById转换() {
        CollabTaskSetMapper mapper = mock(CollabTaskSetMapper.class);
        CollabTaskSetStorePortImpl adapter = new CollabTaskSetStorePortImpl(mapper);
        when(mapper.updateById(any(CollabTaskSetPO.class))).thenReturn(1);
        CollabTaskSet entity = setStub();
        assertEquals(1, adapter.updateById(entity));
        ArgumentCaptor<CollabTaskSetPO> cap = ArgumentCaptor.forClass(CollabTaskSetPO.class);
        verify(mapper).updateById(cap.capture());
        assertSetPo(cap.getValue(), 1L);
        verify(entity, never()).setId(any());

        CollabTaskSetPO po = new CollabTaskSetPO();
        adapter.updateById(po);
        verify(mapper).updateById(same(po));
    }

    // ==================== 保存视图 ====================

    private static CollabTaskView viewStub() {
        CollabTaskView e = mock(CollabTaskView.class);
        when(e.getId()).thenReturn(1L);
        when(e.getUserId()).thenReturn(99L);
        when(e.getName()).thenReturn("我的视图");
        when(e.getQuery()).thenReturn("{\"status\":2}");
        when(e.getCreateTime()).thenReturn(T1);
        when(e.getUpdateTime()).thenReturn(T2);
        when(e.getDelFlag()).thenReturn(0);
        when(e.getTenantId()).thenReturn("000000");
        return e;
    }

    private static void assertViewPo(CollabTaskViewPO po, long expectedId) {
        assertEquals(expectedId, po.getId());
        assertEquals(99L, po.getUserId());
        assertEquals("我的视图", po.getName());
        assertEquals("{\"status\":2}", po.getQuery());
        assertEquals(T1, po.getCreateTime());
        assertEquals(T2, po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("视图：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 视图insert转换与主键回填() {
        CollabTaskViewMapper mapper = mock(CollabTaskViewMapper.class);
        CollabTaskViewStorePortImpl adapter = new CollabTaskViewStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTaskViewPO.class))).thenAnswer(inv -> {
            CollabTaskViewPO p = inv.getArgument(0, CollabTaskViewPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTaskView entity = viewStub();
        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTaskViewPO> cap = ArgumentCaptor.forClass(CollabTaskViewPO.class);
        verify(mapper).insert(cap.capture());
        assertEquals(1L, idAtInsert.get());
        assertEquals(99L, cap.getValue().getId());
        assertViewPo(cap.getValue(), 99L);
        verify(entity).setId(99L);

        CollabTaskViewPO po = new CollabTaskViewPO();
        adapter.insert(po);
        verify(mapper).insert(same(po));
    }

    @Test
    @DisplayName("视图：updateById 非 PO 全字段拷贝不回写主键，PO 直通同一实例")
    void 视图updateById转换() {
        CollabTaskViewMapper mapper = mock(CollabTaskViewMapper.class);
        CollabTaskViewStorePortImpl adapter = new CollabTaskViewStorePortImpl(mapper);
        when(mapper.updateById(any(CollabTaskViewPO.class))).thenReturn(1);
        CollabTaskView entity = viewStub();
        assertEquals(1, adapter.updateById(entity));
        ArgumentCaptor<CollabTaskViewPO> cap = ArgumentCaptor.forClass(CollabTaskViewPO.class);
        verify(mapper).updateById(cap.capture());
        assertViewPo(cap.getValue(), 1L);
        verify(entity, never()).setId(any());

        CollabTaskViewPO po = new CollabTaskViewPO();
        adapter.updateById(po);
        verify(mapper).updateById(same(po));
    }

    // ==================== 收集表单 ====================

    private static CollabTaskForm formStub() {
        CollabTaskForm e = mock(CollabTaskForm.class);
        when(e.getId()).thenReturn(1L);
        when(e.getName()).thenReturn("收集表");
        when(e.getToken()).thenReturn("tk123");
        when(e.getProjectId()).thenReturn(22L);
        when(e.getEnabled()).thenReturn(1);
        when(e.getFieldMapping()).thenReturn("{\"title\":\"summary\"}");
        when(e.getCreateBy()).thenReturn(44L);
        when(e.getCreateTime()).thenReturn(T1);
        when(e.getDelFlag()).thenReturn(0);
        when(e.getTenantId()).thenReturn("000000");
        return e;
    }

    private static void assertFormPo(CollabTaskFormPO po, long expectedId) {
        assertEquals(expectedId, po.getId());
        assertEquals("收集表", po.getName());
        assertEquals("tk123", po.getToken());
        assertEquals(22L, po.getProjectId());
        assertEquals(1, po.getEnabled());
        assertEquals("{\"title\":\"summary\"}", po.getFieldMapping());
        assertEquals(44L, po.getCreateBy());
        assertEquals(T1, po.getCreateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("表单：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 表单insert转换与主键回填() {
        CollabTaskFormMapper mapper = mock(CollabTaskFormMapper.class);
        CollabTaskFormStorePortImpl adapter = new CollabTaskFormStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTaskFormPO.class))).thenAnswer(inv -> {
            CollabTaskFormPO p = inv.getArgument(0, CollabTaskFormPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTaskForm entity = formStub();
        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTaskFormPO> cap = ArgumentCaptor.forClass(CollabTaskFormPO.class);
        verify(mapper).insert(cap.capture());
        assertEquals(1L, idAtInsert.get());
        assertEquals(99L, cap.getValue().getId());
        assertFormPo(cap.getValue(), 99L);
        verify(entity).setId(99L);

        CollabTaskFormPO po = new CollabTaskFormPO();
        adapter.insert(po);
        verify(mapper).insert(same(po));
    }

    @Test
    @DisplayName("表单：updateById 非 PO 全字段拷贝不回写主键，PO 直通同一实例")
    void 表单updateById转换() {
        CollabTaskFormMapper mapper = mock(CollabTaskFormMapper.class);
        CollabTaskFormStorePortImpl adapter = new CollabTaskFormStorePortImpl(mapper);
        when(mapper.updateById(any(CollabTaskFormPO.class))).thenReturn(1);
        CollabTaskForm entity = formStub();
        assertEquals(1, adapter.updateById(entity));
        ArgumentCaptor<CollabTaskFormPO> cap = ArgumentCaptor.forClass(CollabTaskFormPO.class);
        verify(mapper).updateById(cap.capture());
        assertFormPo(cap.getValue(), 1L);
        verify(entity, never()).setId(any());

        CollabTaskFormPO po = new CollabTaskFormPO();
        adapter.updateById(po);
        verify(mapper).updateById(same(po));
    }

    // ==================== 自动化规则 ====================

    private static CollabTaskAutomation automationStub() {
        CollabTaskAutomation e = mock(CollabTaskAutomation.class);
        when(e.getId()).thenReturn(11L);
        when(e.getName()).thenReturn("到期提醒");
        when(e.getProjectId()).thenReturn(22L);
        when(e.getTriggerType()).thenReturn("due");
        when(e.getActionType()).thenReturn("notify");
        when(e.getEnabled()).thenReturn(1);
        when(e.getTriggerConfig()).thenReturn("{\"to\":3}");
        when(e.getActionConfig()).thenReturn("{\"text\":\"hi\"}");
        when(e.getCreateBy()).thenReturn(44L);
        when(e.getCreateTime()).thenReturn(T1);
        when(e.getUpdateBy()).thenReturn(55L);
        when(e.getUpdateTime()).thenReturn(T2);
        when(e.getDelFlag()).thenReturn(0);
        when(e.getTenantId()).thenReturn("000000");
        return e;
    }

    private static void assertAutomationPo(CollabTaskAutomationPO po, long expectedId) {
        assertEquals(expectedId, po.getId());
        assertEquals("到期提醒", po.getName());
        assertEquals(22L, po.getProjectId());
        assertEquals("due", po.getTriggerType());
        assertEquals("notify", po.getActionType());
        assertEquals(1, po.getEnabled());
        assertEquals("{\"to\":3}", po.getTriggerConfig());
        assertEquals("{\"text\":\"hi\"}", po.getActionConfig());
        assertEquals(44L, po.getCreateBy());
        assertEquals(T1, po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(T2, po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("自动化规则：insert 非 PO 全字段拷贝并回填主键，PO 直通同一实例")
    void 自动化规则insert转换与主键回填() {
        CollabTaskAutomationMapper mapper = mock(CollabTaskAutomationMapper.class);
        CollabTaskAutomationStorePortImpl adapter = new CollabTaskAutomationStorePortImpl(mapper);
        AtomicLong idAtInsert = new AtomicLong(-1);
        when(mapper.insert(any(CollabTaskAutomationPO.class))).thenAnswer(inv -> {
            CollabTaskAutomationPO p = inv.getArgument(0, CollabTaskAutomationPO.class);
            if (p.getId() != null) {
                idAtInsert.set(p.getId());
            }
            p.setId(99L);
            return 1;
        });
        CollabTaskAutomation entity = automationStub();
        assertEquals(1, adapter.insert(entity));
        ArgumentCaptor<CollabTaskAutomationPO> cap = ArgumentCaptor.forClass(CollabTaskAutomationPO.class);
        verify(mapper).insert(cap.capture());
        assertEquals(11L, idAtInsert.get());
        assertEquals(99L, cap.getValue().getId());
        assertAutomationPo(cap.getValue(), 99L);
        verify(entity).setId(99L);

        CollabTaskAutomationPO po = new CollabTaskAutomationPO();
        adapter.insert(po);
        verify(mapper).insert(same(po));
    }

    @Test
    @DisplayName("自动化规则：updateById 非 PO 全字段拷贝不回写主键，PO 直通同一实例")
    void 自动化规则updateById转换() {
        CollabTaskAutomationMapper mapper = mock(CollabTaskAutomationMapper.class);
        CollabTaskAutomationStorePortImpl adapter = new CollabTaskAutomationStorePortImpl(mapper);
        when(mapper.updateById(any(CollabTaskAutomationPO.class))).thenReturn(1);
        CollabTaskAutomation entity = automationStub();
        assertEquals(1, adapter.updateById(entity));
        ArgumentCaptor<CollabTaskAutomationPO> cap = ArgumentCaptor.forClass(CollabTaskAutomationPO.class);
        verify(mapper).updateById(cap.capture());
        assertAutomationPo(cap.getValue(), 11L);
        verify(entity, never()).setId(any());

        CollabTaskAutomationPO po = new CollabTaskAutomationPO();
        adapter.updateById(po);
        verify(mapper).updateById(same(po));
    }
}