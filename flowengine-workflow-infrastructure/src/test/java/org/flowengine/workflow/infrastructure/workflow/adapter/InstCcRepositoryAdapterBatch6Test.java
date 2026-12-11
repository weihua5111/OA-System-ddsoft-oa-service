package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstCcRepositoryAdapter} 第六批新增方法的委托契约测试
 * （ProcessInfoApplicationService 注入端口化）。
 *
 * <p>钉死：countByModelIdAndCcTimeRange 三参 / countByInstIdAndUserId 两参
 * 原样转交各自定义 SQL，返回值不做加工，异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstCcRepositoryAdapter 委托契约（第六批）")
@Tag("dev")
class InstCcRepositoryAdapterBatch6Test {

    @Mock
    private InstCCMapper instCCMapper;

    @InjectMocks
    private InstCcRepositoryAdapter adapter;

    @Test
    @DisplayName("countByModelIdAndCcTimeRange：三参原样转交，计数不做加工，异常不吞")
    void 月度抄送计数薄委托() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 1, 0, 0);
        when(instCCMapper.countByModelIdAndCcTimeRange("model-1", start, end)).thenReturn(5L);

        assertThat(adapter.countByModelIdAndCcTimeRange("model-1", start, end)).isEqualTo(5L);

        verify(instCCMapper).countByModelIdAndCcTimeRange("model-1", start, end);
        verifyNoMoreInteractions(instCCMapper);

        when(instCCMapper.countByModelIdAndCcTimeRange("model-2", start, end))
                .thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.countByModelIdAndCcTimeRange("model-2", start, end))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @DisplayName("countByInstIdAndUserId：两参原样转交，int 返回值不做加工")
    void 订阅计数薄委托() {
        when(instCCMapper.countByInstIdAndUserId("inst-001", "1001")).thenReturn(1);

        assertThat(adapter.countByInstIdAndUserId("inst-001", "1001")).isEqualTo(1);

        verify(instCCMapper).countByInstIdAndUserId("inst-001", "1001");
        verifyNoMoreInteractions(instCCMapper);
    }
}