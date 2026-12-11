package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepSignUserRepositoryAdapter} 第七批新增方法的委托契约测试
 * （UrgeApplicationService 注入端口化）。
 *
 * <p>钉死：incrementUrgeNum 两参薄委托自定义 SQL
 * （SET urge_num=COALESCE(urge_num,0)+1，仅未办且未软删行），影响行数不做加工。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSignUserRepositoryAdapter 委托契约（第七批）")
@Tag("dev")
class StepSignUserRepositoryAdapterBatch7Test {

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @InjectMocks
    private StepSignUserRepositoryAdapter adapter;

    @Test
    @DisplayName("incrementUrgeNum：两参原样转交，影响行数不做加工")
    void incrementUrgeNum薄委托() {
        when(stepSignUserMapper.incrementUrgeNum("inst-001", "2001")).thenReturn(1);

        assertThat(adapter.incrementUrgeNum("inst-001", "2001")).isEqualTo(1);
        verify(stepSignUserMapper).incrementUrgeNum("inst-001", "2001");
        verifyNoMoreInteractions(stepSignUserMapper);
    }

    @Test
    @DisplayName("incrementUrgeNum：未命中待办行返回 0 原样透传")
    void incrementUrgeNum未命中返回0() {
        when(stepSignUserMapper.incrementUrgeNum("inst-001", "2002")).thenReturn(0);

        assertThat(adapter.incrementUrgeNum("inst-001", "2002")).isZero();
    }
}