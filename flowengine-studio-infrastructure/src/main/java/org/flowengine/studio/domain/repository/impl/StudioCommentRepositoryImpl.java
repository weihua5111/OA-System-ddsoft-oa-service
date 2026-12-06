package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioCommentMapper;
import org.flowengine.studio.domain.model.entity.StudioComment;
import org.flowengine.studio.domain.repository.StudioCommentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 评论仓储实现（DDD Infrastructure 层）
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioCommentRepositoryImpl implements StudioCommentRepository {

    private final StudioCommentMapper studioCommentMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioComment> selectListByProject(Long projectId, Long pageId) {
        LambdaQueryWrapper<StudioComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComment::getProjectId, projectId)
               .eq(pageId != null, StudioComment::getPageId, pageId)
               .eq(StudioComment::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComment::getCreateTime);
        return studioCommentMapper.selectList(wrapper);
    }

    @Override
    public StudioComment selectById(Long id) {
        LambdaQueryWrapper<StudioComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComment::getId, id).eq(StudioComment::getDelFlag, NOT_DELETED);
        return studioCommentMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioComment entity) {
        return studioCommentMapper.insert(entity);
    }

    @Override
    public int updateById(StudioComment entity) {
        return studioCommentMapper.updateById(entity);
    }

    /**
     * 批量逻辑删除时同时覆盖 parentId 命中的回复。
     * 调用方传入顶层评论 id 时，其下所有回复也必须一并删除，
     * 否则会留下挂空的孤儿回复，前端渲染评论会话时会出现"回复无父级"的异常状态。
     */
    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.and(w -> w.in(StudioComment::getId, ids)
                          .or()
                          .in(StudioComment::getParentId, ids))
               .eq(StudioComment::getDelFlag, NOT_DELETED)
               .set(StudioComment::getDelFlag, DELETED)
               .set(StudioComment::getUpdateTime, LocalDateTime.now());
        int rows = studioCommentMapper.update(null, wrapper);
        log.debug("[StudioComment] 逻辑删除 {} 条记录（含回复）, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public List<StudioComment> selectReplies(Long parentId) {
        LambdaQueryWrapper<StudioComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComment::getParentId, parentId)
               .eq(StudioComment::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComment::getCreateTime);
        return studioCommentMapper.selectList(wrapper);
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioComment::getProjectId, projectId)
               .eq(StudioComment::getDelFlag, NOT_DELETED)
               .set(StudioComment::getDelFlag, DELETED)
               .set(StudioComment::getUpdateTime, LocalDateTime.now());
        int rows = studioCommentMapper.update(null, wrapper);
        log.debug("[StudioComment] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }

    @Override
    public long countUnresolvedByProject(Long projectId) {
        // 徽章 badge_unread 语义，查询条件与原 StudioBadgeDatasetApplicationService 内联版逐字一致
        return studioCommentMapper.selectCount(new LambdaQueryWrapper<StudioComment>()
                .eq(StudioComment::getProjectId, projectId)
                .eq(StudioComment::getDelFlag, NOT_DELETED)
                .and(wrapper -> wrapper.isNull(StudioComment::getResolved)
                        .or()
                        .ne(StudioComment::getResolved, "1")));
    }
}
