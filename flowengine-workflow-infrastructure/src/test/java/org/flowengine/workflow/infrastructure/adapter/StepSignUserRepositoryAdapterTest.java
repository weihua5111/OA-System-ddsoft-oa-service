package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepSignUserRepositoryAdapter} 的委托契约测试（AD-002 第一批）。
 *
 * <p>application 层测试把端口 mock 掉了，过不到实现；「薄委托 + 逐字段转换」
 * 的真正载体是这个适配器，这里钉死三件事：
 * <ol>
 *   <li>参数原样透传、SQL 口径由 Mapper 既有方法承载（不调错方法）；</li>
 *   <li>PO ↔ 领域模型逐字段互转不丢字段、不做口径转换（含 procVersion/modelId
 *       在 selectByTaskId 未选列时保持 null 的既有口径）；</li>
 *   <li>不吞异常、null 列表原样返回 null（不做兜底替换）。</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSignUserRepositoryAdapter 委托契约")
@Tag("dev")
class StepSignUserRepositoryAdapterTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String TASK_ID = "task-001";

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private StepSignUserRepositoryAdapter adapter;

    private static StepSignUserPO fullPO() {
        StepSignUserPO po = new StepSignUserPO();
        po.setId(9L);
        po.setStepSignUserId("ssu-001");
        po.setInstid(INST_ID);
        po.setProcKey("leaveProcess");
        po.setStepid(STEP_ID);
        po.setUserId("1001");
        po.setUserType(2);
        po.setSortNo(3);
        po.setDealStatus(0);
        po.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setReadTime(LocalDateTime.of(2026, 12, 12, 11, 0));
        po.setDealTime(LocalDateTime.of(2026, 12, 12, 12, 0));
        po.setShowStatus(1);
        po.setJumpStatus(0);
        po.setTempStatus(1);
        po.setTransferStatus(0);
        po.setTaskId(TASK_ID);
        po.setUrgeNum(2);
        po.setDelFlag(0);
        po.setProcVersion(7);
        po.setModelId("model-001");
        return po;
    }

    @Test
    @DisplayName("findByTaskId：委托 selectByTaskId，逐字段转换不丢字段")
    void findByTaskId_should_delegate_and_map_all_fields() {
        when(stepSignUserMapper.selectByTaskId(TASK_ID)).thenReturn(fullPO());

        StepSignUser row = adapter.findByTaskId(TASK_ID);

        assertThat(row.getId()).isEqualTo(9L);
        assertThat(row.getStepSignUserId()).isEqualTo("ssu-001");
        assertThat(row.getInstid()).isEqualTo(INST_ID);
        assertThat(row.getProcKey()).isEqualTo("leaveProcess");
        assertThat(row.getStepid()).isEqualTo(STEP_ID);
        assertThat(row.getStepId()).isEqualTo(STEP_ID);
        assertThat(row.getUserId()).isEqualTo("1001");
        assertThat(row.getUserType()).isEqualTo(2);
        assertThat(row.getSortNo()).isEqualTo(3);
        assertThat(row.getDealStatus()).isEqualTo(0);
        assertThat(row.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(row.getReadTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 11, 0));
        assertThat(row.getDealTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 12, 0));
        assertThat(row.getShowStatus()).isEqualTo(1);
        assertThat(row.getJumpStatus()).isEqualTo(0);
        assertThat(row.getTempStatus()).isEqualTo(1);
        assertThat(row.getTransferStatus()).isEqualTo(0);
        assertThat(row.getTaskId()).isEqualTo(TASK_ID);
        assertThat(row.getUrgeNum()).isEqualTo(2);
        assertThat(row.getDelFlag()).isEqualTo(0);
        assertThat(row.getProcVersion()).isEqualTo(7);
        assertThat(row.getModelId()).isEqualTo("model-001");
        verify(stepSignUserMapper).selectByTaskId(TASK_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("findByTaskId：未命中返回 null；未选列的 procVersion/modelId 保持 null")
    void findByTaskId_should_return_null_when_missing_and_keep_unselected_columns_null() {
        when(stepSignUserMapper.selectByTaskId(TASK_ID)).thenReturn(null);
        assertThat(adapter.findByTaskId(TASK_ID)).isNull();

        // selectByTaskId 的 SELECT 列表不含 proc_version/model_id，PO 上恒为 null
        StepSignUserPO po = fullPO();
        po.setProcVersion(null);
        po.setModelId(null);
        when(stepSignUserMapper.selectByTaskId(TASK_ID)).thenReturn(po);
        StepSignUser row = adapter.findByTaskId(TASK_ID);
        assertThat(row.getProcVersion()).isNull();
        assertThat(row.getModelId()).isNull();
    }

    @Test
    @DisplayName("listByInstIdAndStepId：委托 selectByInstIdAndStepId（整行投影，非最小投影）")
    void listByInstIdAndStepId_should_delegate_full_row_query() {
        when(stepSignUserMapper.selectByInstIdAndStepId(INST_ID, STEP_ID))
                .thenReturn(List.of(fullPO()));

        List<StepSignUser> rows = adapter.listByInstIdAndStepId(INST_ID, STEP_ID);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getSortNo()).isEqualTo(3);
        assertThat(rows.get(0).getUserId()).isEqualTo("1001");
        verify(stepSignUserMapper).selectByInstIdAndStepId(INST_ID, STEP_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listByInstIdAndStepId：Mapper 返回 null 时原样返回 null，不做兜底替换")
    void listByInstIdAndStepId_should_pass_null_through() {
        when(stepSignUserMapper.selectByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(null);

        assertThat(adapter.listByInstIdAndStepId(INST_ID, STEP_ID)).isNull();
    }

    @Test
    @DisplayName("insertIgnore：逐字段转 PO 后委托 insertIgnore，返回影响行数原样透传")
    void insertIgnore_should_convert_all_fields_and_delegate() {
        StepSignUser row = new StepSignUser();
        row.setStepSignUserId("ssu-new");
        row.setInstid(INST_ID);
        row.setProcKey("leaveProcess");
        row.setStepid(STEP_ID);
        row.setUserId("1002");
        row.setUserType(2);
        row.setSortNo(4);
        row.setDealStatus(0);
        row.setCreateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        row.setShowStatus(1);
        row.setJumpStatus(0);
        row.setTempStatus(1);
        row.setTransferStatus(0);
        row.setTaskId(TASK_ID);
        row.setDelFlag(0);
        row.setProcVersion(7);
        row.setModelId("model-001");
        when(stepSignUserMapper.insertIgnore(any(StepSignUserPO.class))).thenReturn(1);

        int affected = adapter.insertIgnore(row);

        assertThat(affected).isEqualTo(1);
        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).insertIgnore(captor.capture());
        StepSignUserPO po = captor.getValue();
        assertThat(po.getStepSignUserId()).isEqualTo("ssu-new");
        assertThat(po.getInstid()).isEqualTo(INST_ID);
        assertThat(po.getProcKey()).isEqualTo("leaveProcess");
        assertThat(po.getStepid()).isEqualTo(STEP_ID);
        assertThat(po.getUserId()).isEqualTo("1002");
        assertThat(po.getUserType()).isEqualTo(2);
        assertThat(po.getSortNo()).isEqualTo(4);
        assertThat(po.getDealStatus()).isEqualTo(0);
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getShowStatus()).isEqualTo(1);
        assertThat(po.getJumpStatus()).isEqualTo(0);
        assertThat(po.getTempStatus()).isEqualTo(1);
        assertThat(po.getTransferStatus()).isEqualTo(0);
        assertThat(po.getTaskId()).isEqualTo(TASK_ID);
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getProcVersion()).isEqualTo(7);
        assertThat(po.getModelId()).isEqualTo("model-001");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("insertIgnore：并发重复返回 0 原样透传；Mapper 异常原样上抛")
    void insertIgnore_should_pass_zero_and_propagate_exception() {
        when(stepSignUserMapper.insertIgnore(any(StepSignUserPO.class))).thenReturn(0);
        assertThat(adapter.insertIgnore(new StepSignUser())).isEqualTo(0);

        RuntimeException boom = new RuntimeException("db down");
        when(stepSignUserMapper.insertIgnore(any(StepSignUserPO.class))).thenThrow(boom);
        assertThatThrownBy(() -> adapter.insertIgnore(new StepSignUser()))
                .isSameAs(boom);
    }

    // ====================  AD-002 第二批新增（执行/转交/委托/回退服务注入端口化） ====================

    @Test
    @DisplayName("updateByTaskIdAndUserId：三参按原顺序透传，影响行数原样返回（含 CAS 返回 0）")
    void updateByTaskIdAndUserId_should_delegate_verbatim() {
        when(stepSignUserMapper.updateByTaskIdAndUserId(TASK_ID, "1001", 1)).thenReturn(1);
        assertThat(adapter.updateByTaskIdAndUserId(TASK_ID, "1001", 1)).isEqualTo(1);

        when(stepSignUserMapper.updateByTaskIdAndUserId(TASK_ID, "1002", 1)).thenReturn(0);
        assertThat(adapter.updateByTaskIdAndUserId(TASK_ID, "1002", 1)).isEqualTo(0);

        verify(stepSignUserMapper).updateByTaskIdAndUserId(TASK_ID, "1001", 1);
        verify(stepSignUserMapper).updateByTaskIdAndUserId(TASK_ID, "1002", 1);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("closePendingByTaskId：两参原样透传，影响行数原样返回")
    void closePendingByTaskId_should_delegate_verbatim() {
        when(stepSignUserMapper.closePendingByTaskId(TASK_ID, "1001")).thenReturn(2);

        assertThat(adapter.closePendingByTaskId(TASK_ID, "1001")).isEqualTo(2);
        verify(stepSignUserMapper).closePendingByTaskId(TASK_ID, "1001");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listSignRowsByInstIdAndStepId：最小列查询逐字段转换，未选列字段保持 null")
    void listSignRowsByInstIdAndStepId_should_map_minimal_columns_without_filling() {
        StepSignUserPO po = new StepSignUserPO();
        po.setUserId("1001");
        po.setUserType(2);
        po.setDealStatus(0);
        po.setTaskId(TASK_ID);
        when(stepSignUserMapper.selectSignRowsByInstIdAndStepId(INST_ID, STEP_ID))
                .thenReturn(List.of(po));

        List<StepSignUser> rows = adapter.listSignRowsByInstIdAndStepId(INST_ID, STEP_ID);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getUserId()).isEqualTo("1001");
        assertThat(rows.get(0).getUserType()).isEqualTo(2);
        assertThat(rows.get(0).getDealStatus()).isEqualTo(0);
        assertThat(rows.get(0).getTaskId()).isEqualTo(TASK_ID);
        // 最小列查询未选 proc_version / model_id / sort_no 等列，转换后自然为 null，不做兜底
        assertThat(rows.get(0).getProcVersion()).isNull();
        assertThat(rows.get(0).getModelId()).isNull();
        assertThat(rows.get(0).getSortNo()).isNull();
        verify(stepSignUserMapper).selectSignRowsByInstIdAndStepId(INST_ID, STEP_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listPendingByInstIdAndStepId：待办口径查询逐字段转换（含版本锁字段）")
    void listPendingByInstIdAndStepId_should_map_all_fields() {
        when(stepSignUserMapper.selectPendingByInstIdAndStepId(INST_ID, STEP_ID))
                .thenReturn(List.of(fullPO()));

        List<StepSignUser> rows = adapter.listPendingByInstIdAndStepId(INST_ID, STEP_ID);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getTaskId()).isEqualTo(TASK_ID);
        assertThat(rows.get(0).getProcVersion()).isEqualTo(7);
        assertThat(rows.get(0).getModelId()).isEqualTo("model-001");
        verify(stepSignUserMapper).selectPendingByInstIdAndStepId(INST_ID, STEP_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listLastPusherByInstIds：批量下推人查询原样转交，结果行只有 instId/userId 有值")
    void listLastPusherByInstIds_should_delegate_and_map() {
        StepSignUserPO po = new StepSignUserPO();
        po.setInstid(INST_ID);
        po.setUserId("1001");
        when(stepSignUserMapper.selectLastPusherByInstIds(List.of(INST_ID)))
                .thenReturn(List.of(po));

        List<StepSignUser> rows = adapter.listLastPusherByInstIds(List.of(INST_ID));

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getInstid()).isEqualTo(INST_ID);
        assertThat(rows.get(0).getUserId()).isEqualTo("1001");
        assertThat(rows.get(0).getStepid()).isNull();
        verify(stepSignUserMapper).selectLastPusherByInstIds(List.of(INST_ID));
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listReadInstIdsAtCurrentStep：单参原样透传，字符串列表不做加工")
    void listReadInstIdsAtCurrentStep_should_delegate_verbatim() {
        when(stepSignUserMapper.selectReadInstIdsAtCurrentStep(List.of(INST_ID)))
                .thenReturn(List.of(INST_ID));

        assertThat(adapter.listReadInstIdsAtCurrentStep(List.of(INST_ID)))
                .containsExactly(INST_ID);
        verify(stepSignUserMapper).selectReadInstIdsAtCurrentStep(List.of(INST_ID));
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("softDeletePendingByUserId：三参按原顺序透传，影响行数原样返回")
    void softDeletePendingByUserId_should_delegate_verbatim() {
        when(stepSignUserMapper.softDeletePendingByUserId(INST_ID, STEP_ID, "1001")).thenReturn(2);

        assertThat(adapter.softDeletePendingByUserId(INST_ID, STEP_ID, "1001")).isEqualTo(2);
        verify(stepSignUserMapper).softDeletePendingByUserId(INST_ID, STEP_ID, "1001");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("softDeletePendingByInstIdAndStepId：两参原样透传，影响行数原样返回")
    void softDeletePendingByInstIdAndStepId_should_delegate_verbatim() {
        when(stepSignUserMapper.softDeletePendingByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(3);

        assertThat(adapter.softDeletePendingByInstIdAndStepId(INST_ID, STEP_ID)).isEqualTo(3);
        verify(stepSignUserMapper).softDeletePendingByInstIdAndStepId(INST_ID, STEP_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("updatePendingUserId：四参按原顺序透传，影响行数原样返回")
    void updatePendingUserId_should_delegate_verbatim() {
        when(stepSignUserMapper.updatePendingUserId(INST_ID, STEP_ID, "1001", "1002")).thenReturn(2);

        assertThat(adapter.updatePendingUserId(INST_ID, STEP_ID, "1001", "1002")).isEqualTo(2);
        verify(stepSignUserMapper).updatePendingUserId(INST_ID, STEP_ID, "1001", "1002");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("第二批列表读：Mapper 返回 null 时原样返回 null，不做兜底替换")
    void second_batch_list_reads_should_return_null_when_mapper_returns_null() {
        when(stepSignUserMapper.selectSignRowsByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(null);
        when(stepSignUserMapper.selectPendingByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(null);
        when(stepSignUserMapper.selectLastPusherByInstIds(List.of(INST_ID))).thenReturn(null);

        assertThat(adapter.listSignRowsByInstIdAndStepId(INST_ID, STEP_ID)).isNull();
        assertThat(adapter.listPendingByInstIdAndStepId(INST_ID, STEP_ID)).isNull();
        assertThat(adapter.listLastPusherByInstIds(List.of(INST_ID))).isNull();
    }

    @Test
    @DisplayName("第二批写方法：Mapper 异常原样上抛，不吞不降级")
    void second_batch_writes_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(stepSignUserMapper.updatePendingUserId(INST_ID, STEP_ID, "1001", "1002")).thenThrow(boom);

        assertThatThrownBy(() -> adapter.updatePendingUserId(INST_ID, STEP_ID, "1001", "1002"))
                .isSameAs(boom);
    }

    // ====================  AD-002 第三批新增（TaskSupportService 注入端口化） ====================

    @Test
    @DisplayName("listAllByTaskId：委托 selectAllByTaskId，逐字段转换不丢字段")
    void listAllByTaskId_should_delegate_and_map_all_fields() {
        when(stepSignUserMapper.selectAllByTaskId(TASK_ID)).thenReturn(List.of(fullPO()));

        List<StepSignUser> rows = adapter.listAllByTaskId(TASK_ID);

        assertThat(rows).hasSize(1);
        StepSignUser row = rows.get(0);
        assertThat(row.getInstid()).isEqualTo(INST_ID);
        assertThat(row.getUserId()).isEqualTo("1001");
        assertThat(row.getUserType()).isEqualTo(2);
        assertThat(row.getDealStatus()).isEqualTo(0);
        assertThat(row.getDelFlag()).isEqualTo(0);
        assertThat(row.getTaskId()).isEqualTo(TASK_ID);
        verify(stepSignUserMapper).selectAllByTaskId(TASK_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listByStepId：委托 selectByStepId，逐字段转换；未选列 procVersion/modelId 自然为 null")
    void listByStepId_should_delegate_and_map_fields() {
        StepSignUserPO po = fullPO();
        po.setProcVersion(null);
        po.setModelId(null);
        when(stepSignUserMapper.selectByStepId(STEP_ID)).thenReturn(List.of(po));

        List<StepSignUser> rows = adapter.listByStepId(STEP_ID);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStepid()).isEqualTo(STEP_ID);
        assertThat(rows.get(0).getInstid()).isEqualTo(INST_ID);
        assertThat(rows.get(0).getProcVersion()).isNull();
        assertThat(rows.get(0).getModelId()).isNull();
        verify(stepSignUserMapper).selectByStepId(STEP_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("第三批列表读：Mapper 返回 null 时原样返回 null，不做兜底替换")
    void third_batch_list_reads_should_return_null_when_mapper_returns_null() {
        when(stepSignUserMapper.selectAllByTaskId(TASK_ID)).thenReturn(null);
        when(stepSignUserMapper.selectByStepId(STEP_ID)).thenReturn(null);

        assertThat(adapter.listAllByTaskId(TASK_ID)).isNull();
        assertThat(adapter.listByStepId(STEP_ID)).isNull();
    }

    // ====================  AD-002 第四批新增（OperationApplicationService 注入端口化） ====================

    @Test
    @DisplayName("listByInstId：委托 selectByInstId（不过滤步骤/办理状态），逐字段转换不丢字段")
    void listByInstId_should_delegate_and_map_fields() {
        StepSignUserPO dealt = fullPO();
        dealt.setDealStatus(1);
        // selectByInstId 的 SELECT 列表不含 urge_num/proc_version/model_id，PO 上恒为 null
        StepSignUserPO pending = fullPO();
        pending.setUrgeNum(null);
        pending.setProcVersion(null);
        pending.setModelId(null);
        when(stepSignUserMapper.selectByInstId(INST_ID)).thenReturn(List.of(dealt, pending));

        List<StepSignUser> rows = adapter.listByInstId(INST_ID);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).getDealStatus()).isEqualTo(1);
        assertThat(rows.get(0).getInstid()).isEqualTo(INST_ID);
        assertThat(rows.get(0).getStepid()).isEqualTo(STEP_ID);
        assertThat(rows.get(0).getUserId()).isEqualTo("1001");
        assertThat(rows.get(1).getDealStatus()).isEqualTo(0);
        assertThat(rows.get(1).getUrgeNum()).isNull();
        assertThat(rows.get(1).getProcVersion()).isNull();
        assertThat(rows.get(1).getModelId()).isNull();
        verify(stepSignUserMapper).selectByInstId(INST_ID);
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("listByInstId：Mapper 返回 null 时原样返回 null；异常原样上抛，不吞不降级")
    void listByInstId_should_pass_null_and_propagate_exception() {
        when(stepSignUserMapper.selectByInstId(INST_ID)).thenReturn(null);
        assertThat(adapter.listByInstId(INST_ID)).isNull();

        RuntimeException boom = new RuntimeException("db down");
        when(stepSignUserMapper.selectByInstId(INST_ID)).thenThrow(boom);
        assertThatThrownBy(() -> adapter.listByInstId(INST_ID)).isSameAs(boom);
    }
}