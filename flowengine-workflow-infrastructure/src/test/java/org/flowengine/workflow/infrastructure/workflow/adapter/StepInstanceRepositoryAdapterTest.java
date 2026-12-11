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
}