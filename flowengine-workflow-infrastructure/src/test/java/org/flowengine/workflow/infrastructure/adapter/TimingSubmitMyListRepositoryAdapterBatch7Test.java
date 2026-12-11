package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.TimingSubmitMyListRow;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMyListMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitMyListPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link TimingSubmitMyListRepositoryAdapter} 委托契约测试
 * （AD-002 第七批，TimingSubmitApiService 注入端口化）。
 *
 * <p>钉死：三参顺序（userId/limit/offset）逐字转交、五字段投影收敛、
 * null 列表原样透传、计数薄委托。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TimingSubmitMyListRepositoryAdapter 委托契约（第七批）")
@Tag("dev")
class TimingSubmitMyListRepositoryAdapterBatch7Test {

    @Mock
    private TimingSubmitMyListMapper timingSubmitMyListMapper;

    @InjectMocks
    private TimingSubmitMyListRepositoryAdapter adapter;

    @Test
    @DisplayName("listMyTimingSubmit：三参顺序逐字转交，PO 收敛为五字段领域投影")
    void listMyTimingSubmit三参与五字段投影() {
        LocalDateTime time = LocalDateTime.of(2026, 12, 1, 10, 0);
        TimingSubmitMyListPO po = new TimingSubmitMyListPO();
        po.setTimingId(9L);
        po.setInstId("inst-001");
        po.setTaskId("task-001");
        po.setProcName("请假流程");
        po.setTitle("请假申请");
        po.setStepName("step-001");
        po.setTimingSubmitTime(time);
        po.setStatus(1);
        po.setOpinion("同意");
        po.setCreateTime(time);
        when(timingSubmitMyListMapper.selectMyTimingSubmitList("1001", 10, 20)).thenReturn(List.of(po));

        List<TimingSubmitMyListRow> rows = adapter.listMyTimingSubmit("1001", 10, 20);

        assertThat(rows).hasSize(1);
        TimingSubmitMyListRow row = rows.get(0);
        assertThat(row.instId()).isEqualTo("inst-001");
        assertThat(row.title()).isEqualTo("请假申请");
        assertThat(row.timingSubmitTime()).isEqualTo(time);
        assertThat(row.status()).isEqualTo(1);
        assertThat(row.createTime()).isEqualTo(time);
        verify(timingSubmitMyListMapper).selectMyTimingSubmitList("1001", 10, 20);
        verifyNoMoreInteractions(timingSubmitMyListMapper);
    }

    @Test
    @DisplayName("listMyTimingSubmit：Mapper 返回 null 时原样透传（不做兜底替换）")
    void listMyTimingSubmit_null透传() {
        when(timingSubmitMyListMapper.selectMyTimingSubmitList("1001", 10, 0)).thenReturn(null);

        assertThat(adapter.listMyTimingSubmit("1001", 10, 0)).isNull();
    }

    @Test
    @DisplayName("countMyTimingSubmit：单参薄委托，返回值不做加工")
    void countMyTimingSubmit薄委托() {
        when(timingSubmitMyListMapper.countMyTimingSubmitList("1001")).thenReturn(42L);

        assertThat(adapter.countMyTimingSubmit("1001")).isEqualTo(42L);
        verify(timingSubmitMyListMapper).countMyTimingSubmitList("1001");
        verifyNoMoreInteractions(timingSubmitMyListMapper);
    }
}