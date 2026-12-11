package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.adapter.InstinfoUeditorStampRepositoryAdapter;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstinfoUeditorStampMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstinfoUeditorStampRepositoryAdapter} 的委托契约测试（AD-002 第五批，ProcessInstancePurgeService 注入端口化）。
 *
 * <p>钉死薄委托：参数原样透传、删除行数原样返回、异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstinfoUeditorStampRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class InstinfoUeditorStampRepositoryAdapterBatch5Test {

    @Mock
    private InstinfoUeditorStampMapper instinfoUeditorStampMapper;

    @InjectMocks
    private InstinfoUeditorStampRepositoryAdapter adapter;

    @Test
    @DisplayName("deleteByInstId：单参原样转交，删除行数不做加工")
    void deleteByInstId薄委托() {
        when(instinfoUeditorStampMapper.deleteByInstId("inst-001")).thenReturn(3);

        assertThat(adapter.deleteByInstId("inst-001")).isEqualTo(3);

        verify(instinfoUeditorStampMapper).deleteByInstId("inst-001");
        verifyNoMoreInteractions(instinfoUeditorStampMapper);
    }

    @Test
    @DisplayName("deleteByInstId：Mapper 异常原样上抛，不吞不兜底")
    void deleteByInstId异常不吞() {
        when(instinfoUeditorStampMapper.deleteByInstId("inst-001")).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.deleteByInstId("inst-001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}
