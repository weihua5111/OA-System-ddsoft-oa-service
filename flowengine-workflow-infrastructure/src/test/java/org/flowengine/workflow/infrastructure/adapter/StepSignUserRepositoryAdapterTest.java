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
}