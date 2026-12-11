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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepSignUserRepositoryAdapter} 第六批新增方法的委托契约测试
 * （SubmitPostProcess/StartStep/ProcessInfo 注入端口化）。
 *
 * <p>钉死：insert 全字段转 PO 原样转交 MP insert（与 insertIgnore 的
 * ON CONFLICT DO NOTHING 刻意不同，冲突异常不吞）、markRead 三参薄委托。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSignUserRepositoryAdapter 委托契约（第六批）")
@Tag("dev")
class StepSignUserRepositoryAdapterBatch6Test {

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private StepSignUserRepositoryAdapter adapter;

    @Test
    @DisplayName("insert：全字段转 PO（instid/stepid 兼容访问器口径不变），影响行数不做加工")
    void insert全字段转PO() {
        StepSignUser row = new StepSignUser();
        row.setId(1L);
        row.setStepSignUserId("ssu-001");
        row.setInstid("inst-001");
        row.setProcKey("pk");
        row.setStepid("s1");
        row.setUserId("1001");
        row.setUserType(1);
        row.setSortNo(1);
        row.setDealStatus(0);
        row.setCreateTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        row.setReadTime(LocalDateTime.of(2026, 12, 1, 10, 30));
        row.setDealTime(LocalDateTime.of(2026, 12, 1, 11, 0));
        row.setShowStatus(1);
        row.setJumpStatus(0);
        row.setTempStatus(0);
        row.setTransferStatus(0);
        row.setTaskId("task-001");
        row.setUrgeNum(2);
        row.setDelFlag(0);
        row.setProcVersion(3);
        row.setModelId("m-1");
        when(stepSignUserMapper.insert(any(StepSignUserPO.class))).thenReturn(1);

        assertThat(adapter.insert(row)).isEqualTo(1);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).insert(captor.capture());
        StepSignUserPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(1L);
        assertThat(po.getStepSignUserId()).isEqualTo("ssu-001");
        assertThat(po.getInstid()).isEqualTo("inst-001");
        assertThat(po.getProcKey()).isEqualTo("pk");
        assertThat(po.getStepid()).isEqualTo("s1");
        assertThat(po.getUserId()).isEqualTo("1001");
        assertThat(po.getUserType()).isEqualTo(1);
        assertThat(po.getSortNo()).isEqualTo(1);
        assertThat(po.getDealStatus()).isZero();
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
        assertThat(po.getReadTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 30));
        assertThat(po.getDealTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 11, 0));
        assertThat(po.getShowStatus()).isEqualTo(1);
        assertThat(po.getJumpStatus()).isZero();
        assertThat(po.getTempStatus()).isZero();
        assertThat(po.getTransferStatus()).isZero();
        assertThat(po.getTaskId()).isEqualTo("task-001");
        assertThat(po.getUrgeNum()).isEqualTo(2);
        assertThat(po.getDelFlag()).isZero();
        assertThat(po.getProcVersion()).isEqualTo(3);
        assertThat(po.getModelId()).isEqualTo("m-1");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("insert：Mapper 异常原样上抛（启动链路逐条 try/catch 兜底的前提），不吞不兜底")
    void insert异常不吞() {
        when(stepSignUserMapper.insert(any(StepSignUserPO.class))).thenThrow(new RuntimeException("dup key"));

        assertThatThrownBy(() -> adapter.insert(new StepSignUser()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("dup key");
    }

    @Test
    @DisplayName("markRead：三参原样转交自定义 SQL，影响行数不做加工，异常不吞")
    void markRead薄委托() {
        when(stepSignUserMapper.markRead("inst-001", "s1", "1001")).thenReturn(1);

        assertThat(adapter.markRead("inst-001", "s1", "1001")).isEqualTo(1);

        verify(stepSignUserMapper).markRead("inst-001", "s1", "1001");
        verifyNoMoreInteractions(stepSignUserMapper);

        when(stepSignUserMapper.markRead("inst-002", "s1", "1001")).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.markRead("inst-002", "s1", "1001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}