package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.WfStepDefinition;
import org.flowengine.workflow.infrastructure.workflow.mapper.step.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepDefinitionPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WfStepDefinitionRepositoryAdapter} 委托契约测试（AD-002 第十四批）。
 *
 * <p>钉死薄委托：Mapper 方法与参数原样透传、行数原样返回、异常不吞；
 * NULL 语义直通（列表 null→null、单行未命中→null）；PO↔领域行模型 21 字段
 * 逐字段互转差分=0（含 updateTime 与 exist=false 的 stepOrder/dueDate/
 * timeoutAction/status）；写侧 toPO 仅落 21 字段、其余列保持 null（列集与
 * 迁移前服务直接 new PO 逐字段赋值逐字一致）；insert 的 ASSIGN_ID 主键回填
 * 平移回领域对象。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WfStepDefinitionRepositoryAdapter 委托契约（第十四批）")
@Tag("dev")
class WfStepDefinitionRepositoryAdapterBatch14Test {

    @Mock
    private StepDefinitionMapper stepDefinitionMapper;

    @InjectMocks
    private WfStepDefinitionRepositoryAdapter adapter;

    // ==================== 夹具 ====================

    private static StepDefinitionPO po() {
        StepDefinitionPO po = new StepDefinitionPO();
        po.setId(100L);
        po.setStepId("s-1");
        po.setDefinitionId("def-001");
        po.setProcId("model-x");
        po.setStepName("申请填单");
        po.setStepKey("k-apply");
        po.setStepType("NORMAL");
        po.setStepOrder(3);
        po.setAssigneeType("user");
        po.setAssigneeValue("[1,2]");
        po.setFormId("form-9");
        po.setDueDate(48);
        po.setTimeoutAction("notify");
        po.setAllowBack(Boolean.TRUE);
        po.setAllowTransfer(Boolean.FALSE);
        po.setStatus("ACTIVE");
        po.setDelFlag(0);
        po.setCreateBy("system");
        po.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setUpdateBy("system");
        po.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        return po;
    }

    private static WfStepDefinition model() {
        WfStepDefinition m = new WfStepDefinition();
        m.setId(100L);
        m.setStepId("s-1");
        m.setDefinitionId("def-001");
        m.setProcId("model-x");
        m.setStepName("申请填单");
        m.setStepKey("k-apply");
        m.setStepType("NORMAL");
        m.setStepOrder(3);
        m.setAssigneeType("user");
        m.setAssigneeValue("[1,2]");
        m.setFormId("form-9");
        m.setDueDate(48);
        m.setTimeoutAction("notify");
        m.setAllowBack(Boolean.TRUE);
        m.setAllowTransfer(Boolean.FALSE);
        m.setStatus("ACTIVE");
        m.setDelFlag(0);
        m.setCreateBy("system");
        m.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        m.setUpdateBy("system");
        m.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        return m;
    }

    /** PO→领域 21 字段差分=0 的全量断言。 */
    private static void assertDomainFields(WfStepDefinition m) {
        assertThat(m.getId()).isEqualTo(100L);
        assertThat(m.getStepId()).isEqualTo("s-1");
        assertThat(m.getDefinitionId()).isEqualTo("def-001");
        assertThat(m.getProcId()).isEqualTo("model-x");
        assertThat(m.getStepName()).isEqualTo("申请填单");
        assertThat(m.getStepKey()).isEqualTo("k-apply");
        assertThat(m.getStepType()).isEqualTo("NORMAL");
        assertThat(m.getStepOrder()).isEqualTo(3);
        assertThat(m.getAssigneeType()).isEqualTo("user");
        assertThat(m.getAssigneeValue()).isEqualTo("[1,2]");
        assertThat(m.getFormId()).isEqualTo("form-9");
        assertThat(m.getDueDate()).isEqualTo(48);
        assertThat(m.getTimeoutAction()).isEqualTo("notify");
        assertThat(m.getAllowBack()).isTrue();
        assertThat(m.getAllowTransfer()).isFalse();
        assertThat(m.getStatus()).isEqualTo("ACTIVE");
        assertThat(m.getDelFlag()).isEqualTo(0);
        assertThat(m.getCreateBy()).isEqualTo("system");
        assertThat(m.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 1, 1, 0, 0));
        assertThat(m.getUpdateBy()).isEqualTo("system");
        assertThat(m.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 1, 2, 0, 0));
    }

    // ==================== 读侧 ====================

    @Test
    @DisplayName("findByDefinitionId：参数与行数直通，列表 21 字段全量转换且返回可变列表")
    void findByDefinitionId转换与可变性() {
        when(stepDefinitionMapper.selectByDefinitionId("def-001"))
                .thenReturn(new ArrayList<>(List.of(po())));

        List<WfStepDefinition> result = adapter.findByDefinitionId("def-001");

        assertThat(result).hasSize(1);
        assertDomainFields(result.get(0));
        result.add(model()); // 应用层补虚拟步骤要 add，必须可变
        verify(stepDefinitionMapper).selectByDefinitionId("def-001");
    }

    @Test
    @DisplayName("findByDefinitionId/findByProcId：Mapper 返回 null 原样直通 null（回落判定口径不变）")
    void 列表null直通() {
        when(stepDefinitionMapper.selectByDefinitionId("d")).thenReturn(null);
        when(stepDefinitionMapper.selectByProcId("d")).thenReturn(null);

        assertThat(adapter.findByDefinitionId("d")).isNull();
        assertThat(adapter.findByProcId("d")).isNull();
    }

    @Test
    @DisplayName("findByProcId：原样转交 selectByProcId 注解 SQL（既有 definition_id 过滤怪癖不修正）")
    void findByProcId原样转交() {
        when(stepDefinitionMapper.selectByProcId("def-001")).thenReturn(new ArrayList<>());

        assertThat(adapter.findByProcId("def-001")).isEmpty();
        verify(stepDefinitionMapper).selectByProcId("def-001");
        verifyNoMoreInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("findByStepId/findByDefinitionIdAndStepKey/findById：单行命中转换、未命中直通 null")
    void 单行读转换与null直通() {
        when(stepDefinitionMapper.selectByStepId("s-1")).thenReturn(po());
        when(stepDefinitionMapper.selectByDefinitionIdAndStepKey("d", "k")).thenReturn(po());
        when(stepDefinitionMapper.selectById(100L)).thenReturn(null);

        assertDomainFields(adapter.findByStepId("s-1"));
        assertDomainFields(adapter.findByDefinitionIdAndStepKey("d", "k"));
        assertThat(adapter.findById(100L)).isNull();
    }

    @Test
    @DisplayName("existsByStepKey：三参含 -1 哨兵原样透传，COUNT 值不做布尔化")
    void existsByStepKey直通() {
        when(stepDefinitionMapper.existsByStepKey("d", "k", -1L)).thenReturn(2);

        assertThat(adapter.existsByStepKey("d", "k", -1L)).isEqualTo(2);
        verify(stepDefinitionMapper).existsByStepKey("d", "k", -1L);
    }

    // ==================== 写侧 ====================

    @Test
    @DisplayName("insert：toPO 仅落 21 字段其余 16 列保持 null，主键回填进领域对象，行数原样返回")
    void insert字段集差分零与主键回填() {
        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, StepDefinitionPO.class).setId(777L);
            return 1;
        });
        WfStepDefinition m = model();
        m.setId(null);

        int rows = adapter.insert(m);

        assertThat(rows).isEqualTo(1);
        assertThat(m.getId()).isEqualTo(777L); // 回填平移，应用层日志与判定依赖
        ArgumentCaptor<StepDefinitionPO> captor = ArgumentCaptor.forClass(StepDefinitionPO.class);
        verify(stepDefinitionMapper).insert(captor.capture());
        StepDefinitionPO po = captor.getValue();
        assertThat(po.getStepId()).isEqualTo("s-1");
        assertThat(po.getDefinitionId()).isEqualTo("def-001");
        assertThat(po.getProcId()).isEqualTo("model-x");
        assertThat(po.getStepName()).isEqualTo("申请填单");
        assertThat(po.getStepKey()).isEqualTo("k-apply");
        assertThat(po.getStepType()).isEqualTo("NORMAL");
        assertThat(po.getStepOrder()).isEqualTo(3);
        assertThat(po.getAssigneeType()).isEqualTo("user");
        assertThat(po.getAssigneeValue()).isEqualTo("[1,2]");
        assertThat(po.getFormId()).isEqualTo("form-9");
        assertThat(po.getDueDate()).isEqualTo(48);
        assertThat(po.getTimeoutAction()).isEqualTo("notify");
        assertThat(po.getAllowBack()).isTrue();
        assertThat(po.getAllowTransfer()).isFalse();
        assertThat(po.getStatus()).isEqualTo("ACTIVE");
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getCreateBy()).isEqualTo("system");
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 1, 1, 0, 0));
        assertThat(po.getUpdateBy()).isEqualTo("system");
        assertThat(po.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 1, 2, 0, 0));
        // 未映射列必须保持 null，让 NOT_NULL 策略吃库默认值（列集迁移前后差分=0）
        assertThat(po.getCandidateUsers()).isNull();
        assertThat(po.getCandidateGroups()).isNull();
        assertThat(po.getPriority()).isNull();
        assertThat(po.getFormCustomPath()).isNull();
        assertThat(po.getActionConfigs()).isNull();
        assertThat(po.getConditionExpression()).isNull();
        assertThat(po.getAllowDelegate()).isNull();
        assertThat(po.getAllowAddSign()).isNull();
        assertThat(po.getAllowRemoveSign()).isNull();
        assertThat(po.getSignStrategy()).isNull();
        assertThat(po.getMultiInstanceType()).isNull();
        assertThat(po.getSignCompleteCondition()).isNull();
        assertThat(po.getExecutionListeners()).isNull();
        assertThat(po.getExtensionElements()).isNull();
        assertThat(po.getSortOrder()).isNull();
        assertThat(po.getRemark()).isNull();
    }

    @Test
    @DisplayName("updateById：id 参与转交（BaseMapper 按主键仅更新非 null 字段），行数原样返回")
    void updateById直通() {
        when(stepDefinitionMapper.updateById(any(StepDefinitionPO.class))).thenReturn(0);

        assertThat(adapter.updateById(model())).isEqualTo(0);
        ArgumentCaptor<StepDefinitionPO> captor = ArgumentCaptor.forClass(StepDefinitionPO.class);
        verify(stepDefinitionMapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(100L);
        assertThat(captor.getValue().getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 1, 2, 0, 0));
    }

    @Test
    @DisplayName("deleteById/updateSortOrder：参数与行数原样透传")
    void 删除与排序直通() {
        when(stepDefinitionMapper.deleteById(5L)).thenReturn(1);
        when(stepDefinitionMapper.updateSortOrder(10L, 1, 1, "0")).thenReturn(1);

        assertThat(adapter.deleteById(5L)).isEqualTo(1);
        assertThat(adapter.updateSortOrder(10L, 1, 1, "0")).isEqualTo(1);
        verify(stepDefinitionMapper).deleteById(5L);
        verify(stepDefinitionMapper).updateSortOrder(10L, 1, 1, "0");
    }

    @Test
    @DisplayName("Mapper 异常原样上抛，不吞不兜底（吞异常口径留在应用层）")
    void 异常不吞() {
        when(stepDefinitionMapper.selectByDefinitionId("d")).thenThrow(new RuntimeException("db down"));
        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenThrow(new RuntimeException("dup"));

        assertThatThrownBy(() -> adapter.findByDefinitionId("d"))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
        WfStepDefinition m = model();
        assertThatThrownBy(() -> adapter.insert(m))
                .isInstanceOf(RuntimeException.class).hasMessage("dup");
    }
}
