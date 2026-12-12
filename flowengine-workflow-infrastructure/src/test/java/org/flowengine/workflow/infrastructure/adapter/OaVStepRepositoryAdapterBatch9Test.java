package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.OaVStepMapper;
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
 * {@link OaVStepRepositoryAdapter} 第九批新增方法委托契约测试。
 *
 * <p>钉死 deleteById 走 {@code oaVStepMapper.deleteById}（按主键的 XML 自定义 SQL），
 * 不调错 deleteByVStepId/deleteByModelId。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OaVStepRepositoryAdapter 委托契约（第九批）")
@Tag("dev")
class OaVStepRepositoryAdapterBatch9Test {

    @Mock
    private OaVStepMapper oaVStepMapper;

    @InjectMocks
    private OaVStepRepositoryAdapter adapter;

    @Test
    @DisplayName("deleteById：按主键删除原样转交，影响行数透传")
    void deleteById薄委托() {
        when(oaVStepMapper.deleteById(1L)).thenReturn(1);
        assertThat(adapter.deleteById(1L)).isEqualTo(1);
        verify(oaVStepMapper).deleteById(1L);
        verifyNoMoreInteractions(oaVStepMapper);
    }

    @Test
    @DisplayName("deleteById：未命中返回 0")
    void deleteById未命中() {
        when(oaVStepMapper.deleteById(9L)).thenReturn(0);
        assertThat(adapter.deleteById(9L)).isEqualTo(0);
    }
}