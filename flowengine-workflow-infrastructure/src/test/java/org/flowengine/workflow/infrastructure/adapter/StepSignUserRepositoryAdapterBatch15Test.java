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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link StepSignUserRepositoryAdapter#insertWithoutStepSignUserId} 第十五批委托契约测试。
 *
 * <p>钉死与迁移前 ProcessOperationService.backProcess 直连
 * {@code stepSignUserMapper.insert(new StepSignUserPO() + 六个 setter)} 的逐字等价：
 * stepSignUserId 为 null 时<b>不调用</b> PO setter，列保持 null 由 MP 省略；
 * 与 {@code insert}（convertToPO 无条件触发 UUID 兜底）列集刻意不同源。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSignUserRepositoryAdapter 退回目标办理人插入契约（第十五批）")
@Tag("dev")
class StepSignUserRepositoryAdapterBatch15Test {

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private StepSignUserRepositoryAdapter adapter;

    private static StepSignUser backTargetRow() {
        StepSignUser row = new StepSignUser();
        row.setStepid("step-prev");
        row.setInstid("inst-1");
        row.setUserId("u-2");
        row.setUserType(1);
        row.setDealStatus(0);
        row.setCreateTime(LocalDateTime.of(2026, 12, 13, 9, 0));
        return row;
    }

    @Test
    @DisplayName("insertWithoutStepSignUserId：stepSignUserId 为 null → PO 该列保持 null（兜底不触发），六列逐字对齐")
    void null时跳过兜底setter() {
        when(stepSignUserMapper.insert(any(StepSignUserPO.class))).thenReturn(1);

        assertThat(adapter.insertWithoutStepSignUserId(backTargetRow())).isEqualTo(1);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).insert(captor.capture());
        StepSignUserPO po = captor.getValue();
        // 迁移前调用点不调该 setter → 列不进 INSERT（MP null 列省略）
        assertThat(po.getStepSignUserId()).isNull();
        assertThat(po.getStepid()).isEqualTo("step-prev");
        assertThat(po.getInstid()).isEqualTo("inst-1");
        assertThat(po.getUserId()).isEqualTo("u-2");
        assertThat(po.getUserType()).isEqualTo(1);
        assertThat(po.getDealStatus()).isZero();
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 13, 9, 0));
        // 其余列全 null（调用点同样未触碰）
        assertThat(po.getProcKey()).isNull();
        assertThat(po.getSortNo()).isNull();
        assertThat(po.getTaskId()).isNull();
        assertThat(po.getDelFlag()).isNull();
    }

    @Test
    @DisplayName("insertWithoutStepSignUserId：stepSignUserId 非 null → 原样携带（走 PO setter 但不触发兜底）")
    void 非null原样携带() {
        when(stepSignUserMapper.insert(any(StepSignUserPO.class))).thenReturn(1);
        StepSignUser row = backTargetRow();
        row.setStepSignUserId("sign-fixed");

        adapter.insertWithoutStepSignUserId(row);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper).insert(captor.capture());
        assertThat(captor.getValue().getStepSignUserId()).isEqualTo("sign-fixed");
    }

    @Test
    @DisplayName("对照：既有 insert 无条件转交 setter，null 值也会触发 PO UUID 兜底（两口径不得合并）")
    void 对照insert仍触发兜底() {
        when(stepSignUserMapper.insert(any(StepSignUserPO.class))).thenReturn(1);
        StepSignUser row = backTargetRow();
        row.setStepSignUserId(null);

        adapter.insert(row);

        ArgumentCaptor<StepSignUserPO> captor = ArgumentCaptor.forClass(StepSignUserPO.class);
        verify(stepSignUserMapper, times(1)).insert(captor.capture());
        assertThat(captor.getValue().getStepSignUserId()).hasSize(32).doesNotContain("-");
    }
}
