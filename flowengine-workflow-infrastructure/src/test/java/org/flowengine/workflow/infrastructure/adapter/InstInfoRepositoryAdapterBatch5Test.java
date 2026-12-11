package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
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
 * {@link InstInfoRepositoryAdapter} 第五批新增方法的委托契约测试
 * （ProcessInstancePurgeService 注入端口化）。
 *
 * <p>物理删除是删除敏感操作：钉死单参原样转交 physicalDeleteByInstId 自定义 SQL、
 * 删除行数原样返回（仅用于日志）、异常不吞（事务回滚前提）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class InstInfoRepositoryAdapterBatch5Test {

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @Test
    @DisplayName("physicalDeleteByInstId：单参原样转交，删除行数不做加工")
    void physicalDeleteByInstId薄委托() {
        when(instInfoMapper.physicalDeleteByInstId("inst-001")).thenReturn(1);

        assertThat(adapter.physicalDeleteByInstId("inst-001")).isEqualTo(1);

        verify(instInfoMapper).physicalDeleteByInstId("inst-001");
        verifyNoMoreInteractions(instInfoMapper);
    }

    @Test
    @DisplayName("physicalDeleteByInstId：Mapper 异常原样上抛，不吞不兜底")
    void physicalDeleteByInstId异常不吞() {
        when(instInfoMapper.physicalDeleteByInstId("inst-001")).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.physicalDeleteByInstId("inst-001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}