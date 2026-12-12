package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmTaskComment;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskCommentLikeMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskCommentMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentLikePO;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentPO;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmTaskCommentRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：根评论「置顶 > 加精 > 时间正序 > id」四键排序 + reply_id IS NULL、
 * 点赞切换（已赞物理删除返回 0 / 未赞插入返回 1）、点赞计数 Java 侧分组、
 * 批量逻辑删除 in 口径、null/空集合不触库。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmTaskCommentRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmTaskCommentRepositoryImplTest {

    @Mock
    private FeCrmTaskCommentMapper mapper;

    @Mock
    private FeCrmTaskCommentLikeMapper likeMapper;

    @InjectMocks
    private FeCrmTaskCommentRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmTaskCommentPO.class, FeCrmTaskCommentLikePO.class);
    }

    private static FeCrmTaskCommentPO po(long id) {
        FeCrmTaskCommentPO po = new FeCrmTaskCommentPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    private static FeCrmTaskCommentLikePO likePo(long id, long commentId, long userId) {
        FeCrmTaskCommentLikePO po = new FeCrmTaskCommentLikePO();
        po.setId(id);
        po.setCommentId(commentId);
        po.setUserId(userId);
        return po;
    }

    @Test
    @DisplayName("selectRootPage：task_id + reply_id IS NULL + 软删 + 置顶/加精倒序、时间/id 升序 + 分页透传")
    @SuppressWarnings("unchecked")
    void selectRootPage四键排序() {
        Page<FeCrmTaskCommentPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(5L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        PageResult<FeCrmTaskComment> result = repository.selectRootPage(9L, 2, 10);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(5L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<Page<FeCrmTaskCommentPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskCommentPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10);
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("task_id =").contains("reply_id IS NULL").contains("del_flag =")
                .contains("top_flag DESC").contains("elite_flag DESC")
                .contains("create_time ASC").contains("id ASC");
        assertThat(sql.indexOf("top_flag DESC")).isLessThan(sql.indexOf("elite_flag DESC"));
        assertThat(sql.indexOf("elite_flag DESC")).isLessThan(sql.indexOf("create_time ASC"));
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values()).contains(9L, "0");
    }

    @Test
    @DisplayName("selectChildren：parentIds null/空返回空集不触库；task_id + reply_id in + 软删 + 时间/id 升序")
    @SuppressWarnings("unchecked")
    void selectChildren口径() {
        assertThat(repository.selectChildren(9L, null)).isEmpty();
        assertThat(repository.selectChildren(9L, List.of())).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(2L)));
        assertThat(repository.selectChildren(9L, List.of(1L, 2L))).hasSize(1);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskCommentPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("task_id =").contains("reply_id IN").contains("del_flag =")
                .contains("create_time ASC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(9L, 1L, 2L, "0");
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskCommentPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；异常原样上抛")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmTaskCommentPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmTaskCommentPO.class).setId(88L);
            return 1;
        });
        FeCrmTaskComment entity = new FeCrmTaskComment();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmTaskCommentPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmTaskCommentPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteByIds：null/空计 0 不触库；in ids + 软删 where，set del_flag='1'+update_time")
    @SuppressWarnings("unchecked")
    void deleteByIds批量逻辑删除() {
        assertThat(repository.deleteByIds(null)).isZero();
        assertThat(repository.deleteByIds(List.of())).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);
        assertThat(repository.deleteByIds(List.of(1L, 2L))).isEqualTo(2);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmTaskCommentPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(1L, 2L, "0", "1");
    }

    @Test
    @DisplayName("toggleLike：已赞按主键物理删除返回 0；未赞插入 comment_id+user_id 返回 1")
    @SuppressWarnings("unchecked")
    void toggleLike切换口径() {
        when(likeMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(likePo(66L, 1L, 1001L));
        assertThat(repository.toggleLike(1L, 1001L)).isZero();
        verify(likeMapper).deleteById(66L);
        verify(likeMapper, org.mockito.Mockito.never()).insert(any(FeCrmTaskCommentLikePO.class));

        when(likeMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.toggleLike(1L, 1001L)).isEqualTo(1);
        ArgumentCaptor<FeCrmTaskCommentLikePO> captor = ArgumentCaptor.forClass(FeCrmTaskCommentLikePO.class);
        verify(likeMapper).insert(captor.capture());
        assertThat(captor.getValue().getCommentId()).isEqualTo(1L);
        assertThat(captor.getValue().getUserId()).isEqualTo(1001L);
    }

    @Test
    @DisplayName("toggleLike：存在性查询按 comment_id + user_id + LIMIT 1（点赞表无软删列）")
    @SuppressWarnings("unchecked")
    void toggleLike存在性条件() {
        when(likeMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        repository.toggleLike(1L, 1001L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskCommentLikePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(likeMapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("comment_id =").contains("user_id =").contains("LIMIT 1")
                .doesNotContain("del_flag");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(1L, 1001L);
    }

    @Test
    @DisplayName("countLikes：null/空返回空 Map；只选 comment_id + in，Java 侧分组计数")
    @SuppressWarnings("unchecked")
    void countLikes分组计数() {
        assertThat(repository.countLikes(null)).isEmpty();
        assertThat(repository.countLikes(List.of())).isEmpty();
        verifyNoInteractions(likeMapper);

        when(likeMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(likePo(1L, 1L, 1001L), likePo(2L, 1L, 1002L), likePo(3L, 2L, 1001L)));
        Map<Long, Long> counts = repository.countLikes(List.of(1L, 2L));
        assertThat(counts).containsExactly(
                org.assertj.core.api.Assertions.entry(1L, 2L),
                org.assertj.core.api.Assertions.entry(2L, 1L));
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskCommentLikePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(likeMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).contains("comment_id");
        assertThat(captor.getValue().getSqlSegment()).contains("comment_id IN");
    }

    @Test
    @DisplayName("selectLikedIds：commentIds 空或 userId null 返回空 Set；in + user_id 等值，只回 comment_id 集")
    @SuppressWarnings("unchecked")
    void selectLikedIds口径() {
        assertThat(repository.selectLikedIds(null, 1001L)).isEmpty();
        assertThat(repository.selectLikedIds(List.of(), 1001L)).isEmpty();
        assertThat(repository.selectLikedIds(List.of(1L), null)).isEmpty();
        verifyNoInteractions(likeMapper);

        when(likeMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(likePo(1L, 1L, 1001L), likePo(2L, 2L, 1001L)));
        Set<Long> liked = repository.selectLikedIds(List.of(1L, 2L, 3L), 1001L);
        assertThat(liked).containsExactlyInAnyOrder(1L, 2L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskCommentLikePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(likeMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("comment_id IN").contains("user_id =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(1L, 2L, 3L, 1001L);
    }
}