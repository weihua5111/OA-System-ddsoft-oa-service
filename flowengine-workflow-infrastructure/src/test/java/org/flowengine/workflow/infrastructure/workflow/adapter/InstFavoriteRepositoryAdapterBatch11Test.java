package org.flowengine.workflow.infrastructure.workflow.adapter;

import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstFavoriteRepositoryAdapter} 收藏读写委托契约测试（AD-002 第十一批）。
 *
 * <p>收藏双服务（WorkflowFavorite/InstFavorite）端口化后新消费的四个端口方法在此钉死：
 * save 的领域→PO 四字段平移（id/userId/instId/createTime）与 insert 透传、
 * existsByUserAndInst 的 COUNT>0 收敛语义（0→false，正数→true）、
 * countByUser 原样透传、selectInstIdsByUser 的 (userId, limit, offset) 参数顺序与
 * null/列表原样返回（分页口径 ORDER BY create_time DESC LIMIT/OFFSET 由 Mapper SQL 承载）。
 * 异常一律原样上抛，不吞不降级。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstFavoriteRepositoryAdapter 收藏读写委托契约（第十一批）")
@Tag("dev")
class InstFavoriteRepositoryAdapterBatch11Test {

    private static final String USER_ID = "1001";
    private static final String INST_ID = "inst-001";
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Mock
    private InstFavoriteMapper instFavoriteMapper;

    @InjectMocks
    private InstFavoriteRepositoryAdapter adapter;

    @Test
    @DisplayName("save：领域→PO 四字段平移，insert 透传，返回领域模型回读同一 PO")
    void save应四字段平移并透传insert() {
        InstFavorite favorite = InstFavorite.builder()
                .userId(USER_ID)
                .instId(INST_ID)
                .createTime(T1)
                .build();
        when(instFavoriteMapper.insert(any(InstFavoritePO.class))).thenReturn(1);

        InstFavorite saved = adapter.save(favorite);

        ArgumentCaptor<InstFavoritePO> captor = ArgumentCaptor.forClass(InstFavoritePO.class);
        verify(instFavoriteMapper).insert(captor.capture());
        InstFavoritePO po = captor.getValue();
        assertThat(po.getId()).isNull();
        assertThat(po.getUserId()).isEqualTo(USER_ID);
        assertThat(po.getInstId()).isEqualTo(INST_ID);
        assertThat(po.getCreateTime()).isEqualTo(T1);
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getInstId()).isEqualTo(INST_ID);
        assertThat(saved.getCreateTime()).isEqualTo(T1);
        verifyNoMoreInteractions(instFavoriteMapper);
    }

    @Test
    @DisplayName("save：id 非空时原样平移（不吞 id，由 MP 决定插入语义）")
    void save应平移非空id() {
        InstFavorite favorite = InstFavorite.builder()
                .id(9L)
                .userId(USER_ID)
                .instId(INST_ID)
                .createTime(T1)
                .build();
        when(instFavoriteMapper.insert(any(InstFavoritePO.class))).thenReturn(1);

        InstFavorite saved = adapter.save(favorite);

        ArgumentCaptor<InstFavoritePO> captor = ArgumentCaptor.forClass(InstFavoritePO.class);
        verify(instFavoriteMapper).insert(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(9L);
        assertThat(saved.getId()).isEqualTo(9L);
    }

    @Test
    @DisplayName("save：Mapper 异常原样上抛，不吞不降级")
    void save异常应原样上抛() {
        RuntimeException boom = new RuntimeException("db down");
        when(instFavoriteMapper.insert(any(InstFavoritePO.class))).thenThrow(boom);

        assertThatThrownBy(() -> adapter.save(InstFavorite.builder()
                .userId(USER_ID).instId(INST_ID).createTime(T1).build()))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("existsByUserAndInst：COUNT 0→false，正数→true，参数按原顺序透传")
    void existsByUserAndInst应收敛大于零语义() {
        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(0);
        assertThat(adapter.existsByUserAndInst(USER_ID, INST_ID)).isFalse();

        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(1);
        assertThat(adapter.existsByUserAndInst(USER_ID, INST_ID)).isTrue();

        when(instFavoriteMapper.existsByUserAndInst(USER_ID, INST_ID)).thenReturn(5);
        assertThat(adapter.existsByUserAndInst(USER_ID, INST_ID)).isTrue();

        verify(instFavoriteMapper, org.mockito.Mockito.times(3)).existsByUserAndInst(USER_ID, INST_ID);
        verifyNoMoreInteractions(instFavoriteMapper);
    }

    @Test
    @DisplayName("countByUser：计数原样透传，异常原样上抛")
    void countByUser应原样透传() {
        when(instFavoriteMapper.countByUser(USER_ID)).thenReturn(7);
        assertThat(adapter.countByUser(USER_ID)).isEqualTo(7);
        verify(instFavoriteMapper).countByUser(USER_ID);
        verifyNoMoreInteractions(instFavoriteMapper);

        RuntimeException boom = new RuntimeException("db down");
        when(instFavoriteMapper.countByUser(USER_ID)).thenThrow(boom);
        assertThatThrownBy(() -> adapter.countByUser(USER_ID)).isSameAs(boom);
    }

    @Test
    @DisplayName("selectInstIdsByUser：(userId, limit, offset) 按原顺序透传，列表原样返回")
    void selectInstIdsByUser应按原顺序透传() {
        List<String> ids = List.of("b", "a");
        when(instFavoriteMapper.selectInstIdsByUser(USER_ID, 10, 20)).thenReturn(ids);

        assertThat(adapter.selectInstIdsByUser(USER_ID, 10, 20)).isSameAs(ids);
        verify(instFavoriteMapper).selectInstIdsByUser(USER_ID, 10, 20);
        verifyNoMoreInteractions(instFavoriteMapper);
    }

    @Test
    @DisplayName("selectInstIdsByUser：Mapper 返回 null 原样返回 null，不做兜底替换")
    void selectInstIdsByUserNull应原样返回() {
        when(instFavoriteMapper.selectInstIdsByUser(USER_ID, 20, 0)).thenReturn(null);
        assertThat(adapter.selectInstIdsByUser(USER_ID, 20, 0)).isNull();
    }
}