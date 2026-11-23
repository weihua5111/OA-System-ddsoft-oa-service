package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTaskComment;
import org.flowengine.crm.domain.repository.FeCrmTaskCommentRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskCommentLikeMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskCommentMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentLikePO;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmTaskCommentConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CRM 任务评论仓储实现。
 * 20261123-chenweihua：显式 del_flag 条件与显式逻辑删除（与任务仓储同口径，不加 @TableLogic）。
 * 点赞是轻量交互：唯一索引防重，取消点赞物理删除。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmTaskCommentRepositoryImpl implements FeCrmTaskCommentRepository {

    private final FeCrmTaskCommentMapper mapper;
    private final FeCrmTaskCommentLikeMapper likeMapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public PageResult<FeCrmTaskComment> selectRootPage(Long taskId, int pageNum, int pageSize) {
        LambdaQueryWrapper<FeCrmTaskCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskCommentPO::getTaskId, taskId)
                .isNull(FeCrmTaskCommentPO::getReplyId)
                .eq(FeCrmTaskCommentPO::getDelFlag, NOT_DELETED)
                // 置顶 > 加精 > 时间正序（与文章评论同口径）；id 兜底保证同秒评论顺序稳定
                .orderByDesc(FeCrmTaskCommentPO::getTopFlag)
                .orderByDesc(FeCrmTaskCommentPO::getEliteFlag)
                .orderByAsc(FeCrmTaskCommentPO::getCreateTime)
                .orderByAsc(FeCrmTaskCommentPO::getId);
        Page<FeCrmTaskCommentPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(FeCrmTaskCommentConverter.toDomainList(poPage.getRecords()),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmTaskComment> selectChildren(Long taskId, List<Long> parentIds) {
        if (parentIds == null || parentIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmTaskCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskCommentPO::getTaskId, taskId)
                .in(FeCrmTaskCommentPO::getReplyId, parentIds)
                .eq(FeCrmTaskCommentPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmTaskCommentPO::getCreateTime)
                .orderByAsc(FeCrmTaskCommentPO::getId);
        return FeCrmTaskCommentConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public FeCrmTaskComment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmTaskCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskCommentPO::getId, id)
                .eq(FeCrmTaskCommentPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmTaskCommentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FeCrmTaskComment entity) {
        FeCrmTaskCommentPO po = FeCrmTaskCommentConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmTaskComment entity) {
        return mapper.updateById(FeCrmTaskCommentConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmTaskCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeCrmTaskCommentPO::getId, ids)
                .eq(FeCrmTaskCommentPO::getDelFlag, NOT_DELETED)
                .set(FeCrmTaskCommentPO::getDelFlag, DELETED)
                .set(FeCrmTaskCommentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int toggleLike(Long commentId, Long userId) {
        LambdaQueryWrapper<FeCrmTaskCommentLikePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskCommentLikePO::getCommentId, commentId)
                .eq(FeCrmTaskCommentLikePO::getUserId, userId)
                .last("LIMIT 1");
        FeCrmTaskCommentLikePO exists = likeMapper.selectOne(wrapper);
        if (exists != null) {
            // 已赞 -> 取消（物理删除，唯一索引随之释放）
            likeMapper.deleteById(exists.getId());
            return 0;
        }
        FeCrmTaskCommentLikePO like = new FeCrmTaskCommentLikePO();
        like.setCommentId(commentId);
        like.setUserId(userId);
        likeMapper.insert(like);
        return 1;
    }

    @Override
    public Map<Long, Long> countLikes(List<Long> commentIds) {
        if (commentIds == null || commentIds.isEmpty()) {
            return Map.of();
        }
        // 只取 comment_id 一列，Java 侧分组计数 —— 零裸 SQL 口径下不写 GROUP BY 注解 SQL；
        // 任务级评论量小，整页点赞行一次取回的开销可忽略
        LambdaQueryWrapper<FeCrmTaskCommentLikePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeCrmTaskCommentLikePO::getCommentId)
                .in(FeCrmTaskCommentLikePO::getCommentId, commentIds);
        return likeMapper.selectList(wrapper).stream()
                .collect(Collectors.groupingBy(FeCrmTaskCommentLikePO::getCommentId, Collectors.counting()));
    }

    @Override
    public Set<Long> selectLikedIds(List<Long> commentIds, Long userId) {
        if (commentIds == null || commentIds.isEmpty() || userId == null) {
            return Set.of();
        }
        LambdaQueryWrapper<FeCrmTaskCommentLikePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeCrmTaskCommentLikePO::getCommentId)
                .in(FeCrmTaskCommentLikePO::getCommentId, commentIds)
                .eq(FeCrmTaskCommentLikePO::getUserId, userId);
        return likeMapper.selectList(wrapper).stream()
                .map(FeCrmTaskCommentLikePO::getCommentId)
                .collect(Collectors.toSet());
    }
}