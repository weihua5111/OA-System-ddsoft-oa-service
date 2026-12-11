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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link StepSignUserRepositoryAdapter} 第八批新增/扩展方法委托契约
 * （TaskNextStep/ProcessAdvanced 注入端口化）。
 *
 * <p>锁住：updateById 全字段转 PO（21 字段往返不丢列，MP 仅非 null 列落库的口径
 * 由 Mapper 承载）、insert 的 ASSIGN_ID 主键回写入参领域对象
 * （ProcessAdvancedService.addTempSignUser insert 后读 getId() 组装 signUserId 响应）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSignUserRepositoryAdapter 委托契约（第八批）")
@Tag("dev")
class StepSignUserRepositoryAdapterBatch8Test {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private StepSignUserRepositoryAdapter adapter;

    private static StepSignUser fullRow() {
        StepSignUser row = new StepSignUser();
        row.setId(7L);
        row.setStepSignUserId("ssu-001");
        row.setInstid("inst-001");
        row.setProcKey("leaveProcess");
        row.setStepid("Activity_1");
        row.setUserId("1001");
        row.setUserType(2);
        row.setSortNo(3);
        row.setDealStatus(0);
        row.setCreateTime(T1);
        row.setReadTime(T1.plusHours(1));
        row.setDealTime(T1.plusHours(2));
        row.setShowStatus(1);
        row.setJumpStatus(0);
        row.setTempStatus(0);
        row.setTransferStatus(0);
        row.setTaskId("task-001");
        row.setUrgeNum(2);
        row.setDelFlag(0);
        row.setProcVersion(3);
        row.setModelId("55");
        return row;
    }

    @Test
    @DisplayName("updateById：21 字段全量转 PO 原样转交，影响行数不做加工")
    void 按主键更新全字段转PO() {
        when(stepSignUserMapper.updateById(any(StepSignUserPO.class))).thenReturn(1);

        assertThat(adapter.updateById(fullRow())).isEqualTo(1);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).updateById(captor.capture());
        StepSignUserPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(7L);
        assertThat(po.getStepSignUserId()).isEqualTo("ssu-001");
        assertThat(po.getInstid()).isEqualTo("inst-001");
        assertThat(po.getProcKey()).isEqualTo("leaveProcess");
        assertThat(po.getStepid()).isEqualTo("Activity_1");
        assertThat(po.getUserId()).isEqualTo("1001");
        assertThat(po.getUserType()).isEqualTo(2);
        assertThat(po.getSortNo()).isEqualTo(3);
        assertThat(po.getDealStatus()).isEqualTo(0);
        assertThat(po.getCreateTime()).isEqualTo(T1);
        assertThat(po.getReadTime()).isEqualTo(T1.plusHours(1));
        assertThat(po.getDealTime()).isEqualTo(T1.plusHours(2));
        assertThat(po.getShowStatus()).isEqualTo(1);
        assertThat(po.getJumpStatus()).isEqualTo(0);
        assertThat(po.getTempStatus()).isEqualTo(0);
        assertThat(po.getTransferStatus()).isEqualTo(0);
        assertThat(po.getTaskId()).isEqualTo("task-001");
        assertThat(po.getUrgeNum()).isEqualTo(2);
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getProcVersion()).isEqualTo(3);
        assertThat(po.getModelId()).isEqualTo("55");
    }

    @Test
    @DisplayName("updateById：selectByStepId 未选列（urgeNum/procVersion/modelId）保持 null，不臆造默认值")
    void 按主键更新未选列保持null() {
        StepSignUser row = new StepSignUser();
        row.setId(7L);
        row.setTaskId("task-real");
        when(stepSignUserMapper.updateById(any(StepSignUserPO.class))).thenReturn(1);

        adapter.updateById(row);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).updateById(captor.capture());
        StepSignUserPO po = captor.getValue();
        assertThat(po.getUrgeNum()).isNull();
        assertThat(po.getProcVersion()).isNull();
        assertThat(po.getModelId()).isNull();
        assertThat(po.getTaskId()).isEqualTo("task-real");
    }

    @Test
    @DisplayName("updateById：异常不吞原样上抛")
    void 按主键更新异常不吞() {
        when(stepSignUserMapper.updateById(any(StepSignUserPO.class)))
                .thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.updateById(fullRow()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @DisplayName("insert：ASSIGN_ID 生成的主键回写入参领域对象，影响行数不做加工")
    void 插入主键回写入参() {
        StepSignUser row = new StepSignUser();
        row.setStepSignUserId("ssu-001");
        row.setInstid("inst-001");
        row.setStepid("Activity_1");
        row.setUserId("2002");
        row.setUserType(1);
        row.setDelFlag(0);
        doAnswer(inv -> {
            StepSignUserPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        }).when(stepSignUserMapper).insert(any(StepSignUserPO.class));

        assertThat(adapter.insert(row)).isEqualTo(1);
        assertThat(row.getId()).isEqualTo(99L);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).insert(captor.capture());
        StepSignUserPO po = captor.getValue();
        assertThat(po.getStepSignUserId()).isEqualTo("ssu-001");
        assertThat(po.getInstid()).isEqualTo("inst-001");
        assertThat(po.getStepid()).isEqualTo("Activity_1");
        assertThat(po.getUserId()).isEqualTo("2002");
        assertThat(po.getUserType()).isEqualTo(1);
        assertThat(po.getDelFlag()).isEqualTo(0);
    }
}