package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepInstanceRepositoryAdapter#updatePendingCurhandler} 的委托契约测试
 * （AD-002 第一批，TaskSignService 注入端口化新增方法）。
 *
 * <p>只覆盖本批新增的「当前办理人」同步方法：三参原样透传、影响行数原样返回、
 * 不吞异常。其余既有方法的委托行为不在本批改动范围。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepInstanceRepositoryAdapter updatePendingCurhandler 委托契约")
@Tag("dev")
class StepInstanceRepositoryAdapterTest {

    @Mock
    private InstStepMapper instStepMapper;

    @InjectMocks
    private StepInstanceRepositoryAdapter adapter;

    @Test
    @DisplayName("updatePendingCurhandler：三参按原顺序透传，影响行数原样返回")
    void updatePendingCurhandler_should_delegate_verbatim() {
        when(instStepMapper.updatePendingCurhandler("inst-001", "step-001", "1001,1002"))
                .thenReturn(1);

        int affected = adapter.updatePendingCurhandler("inst-001", "step-001", "1001,1002");

        assertThat(affected).isEqualTo(1);
        verify(instStepMapper).updatePendingCurhandler("inst-001", "step-001", "1001,1002");
        verifyNoMoreInteractions(instStepMapper);
    }

    @Test
    @DisplayName("updatePendingCurhandler：Mapper 异常原样上抛，不吞不降级")
    void updatePendingCurhandler_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        doThrow(boom).when(instStepMapper).updatePendingCurhandler("inst-001", "step-001", "1001");

        assertThatThrownBy(() -> adapter.updatePendingCurhandler("inst-001", "step-001", "1001"))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("updateDealTime：三参按原顺序透传，影响行数原样返回（AD-002 第二批）")
    void updateDealTime_should_delegate_verbatim() {
        when(instStepMapper.updateDealTime("inst-001", "step-001", "1001")).thenReturn(1);

        int affected = adapter.updateDealTime("inst-001", "step-001", "1001");

        assertThat(affected).isEqualTo(1);
        verify(instStepMapper).updateDealTime("inst-001", "step-001", "1001");
        verifyNoMoreInteractions(instStepMapper);
    }

    @Test
    @DisplayName("updateDealTime：已有 deal_time 返回 0 原样透传；Mapper 异常原样上抛（AD-002 第二批）")
    void updateDealTime_should_pass_zero_and_propagate_exception() {
        when(instStepMapper.updateDealTime("inst-001", "step-001", "1001")).thenReturn(0);
        assertThat(adapter.updateDealTime("inst-001", "step-001", "1001")).isEqualTo(0);

        RuntimeException boom = new RuntimeException("db down");
        when(instStepMapper.updateDealTime("inst-001", "step-001", "1001")).thenThrow(boom);
        assertThatThrownBy(() -> adapter.updateDealTime("inst-001", "step-001", "1001"))
                .isSameAs(boom);
    }
}