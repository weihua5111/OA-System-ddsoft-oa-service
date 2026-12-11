package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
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
 * {@link InstFavoriteRepositoryAdapter} 删除委托契约测试（AD-002 第三批）。
 *
 * <p>钉死：新增的 {@code deleteByUserAndInst} 与既有 {@code delete} 走同一条 Mapper 删除，
 * 前者把影响行数原样返回（供调用方写日志），参数顺序不变、不吞异常。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstFavoriteRepositoryAdapter 删除委托契约")
@Tag("dev")
class InstFavoriteRepositoryAdapterTest {

    private static final String USER_ID = "1001";
    private static final String INST_ID = "inst-001";

    @Mock
    private InstFavoriteMapper instFavoriteMapper;

    @InjectMocks
    private InstFavoriteRepositoryAdapter adapter;

    @Test
    @DisplayName("deleteByUserAndInst：两参按原顺序透传，影响行数原样返回")
    void deleteByUserAndInst_should_delegate_and_return_count() {
        when(instFavoriteMapper.deleteByUserAndInst(USER_ID, INST_ID)).thenReturn(2);

        assertThat(adapter.deleteByUserAndInst(USER_ID, INST_ID)).isEqualTo(2);
        verify(instFavoriteMapper).deleteByUserAndInst(USER_ID, INST_ID);
        verifyNoMoreInteractions(instFavoriteMapper);
    }

    @Test
    @DisplayName("deleteByUserAndInst：Mapper 异常原样上抛，不吞不降级")
    void deleteByUserAndInst_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(instFavoriteMapper.deleteByUserAndInst(USER_ID, INST_ID)).thenThrow(boom);

        assertThatThrownBy(() -> adapter.deleteByUserAndInst(USER_ID, INST_ID)).isSameAs(boom);
    }

    @Test
    @DisplayName("delete（void）：仍委托同一条 Mapper 删除，行为不变")
    void delete_should_still_delegate() {
        when(instFavoriteMapper.deleteByUserAndInst(USER_ID, INST_ID)).thenReturn(1);

        adapter.delete(USER_ID, INST_ID);

        verify(instFavoriteMapper).deleteByUserAndInst(USER_ID, INST_ID);
        verifyNoMoreInteractions(instFavoriteMapper);
    }
}