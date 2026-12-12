package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstUrgeRepositoryAdapter} 第十批新增方法委托契约测试。
 *
 * <p>钉死 countByToUserId 薄委托（单参原样转交、返回值不做加工、异常不吞）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstUrgeRepositoryAdapter 委托契约（第十批）")
@Tag("dev")
class InstUrgeRepositoryAdapterBatch10Test {

    @Mock
    private InstUrgeMapper instUrgeMapper;

    @InjectMocks
    private InstUrgeRepositoryAdapter adapter;

    @Test
    @DisplayName("countByToUserId：单参原样转交，返回值不做加工")
    void countByToUserId委托() {
        when(instUrgeMapper.countByToUserId("1001")).thenReturn(5);

        assertThat(adapter.countByToUserId("1001")).isEqualTo(5);
        verifyNoMoreInteractions(instUrgeMapper);
    }

    @Test
    @DisplayName("countByToUserId：Mapper 异常原样上抛，不吞不兜底")
    void countByToUserId异常不吞() {
        when(instUrgeMapper.countByToUserId("1001")).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.countByToUserId("1001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}