package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormCommentMapper;
import org.flowengine.superform.domain.model.entity.SuperFormComment;
import org.flowengine.superform.domain.repository.SuperFormCommentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单实例评论仓储实现（DDD Infrastructure 层）
 * <p>
 * 20261108-chenweihua：新增评论仓储实现。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormCommentRepositoryImpl implements SuperFormCommentRepository {

    private final SuperFormCommentMapper superFormCommentMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<SuperFormComment> selectByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormComment::getInstanceId, instanceId)
               .eq(SuperFormComment::getDelFlag, NOT_DELETED)
               .orderByAsc(SuperFormComment::getCreateTime);
        return superFormCommentMapper.selectList(wrapper);
    }

    @Override
    public SuperFormComment selectById(Long id) {
        LambdaQueryWrapper<SuperFormComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormComment::getId, id)
               .eq(SuperFormComment::getDelFlag, NOT_DELETED);
        return superFormCommentMapper.selectOne(wrapper);
    }

    @Override
    public int insert(SuperFormComment entity) {
        return superFormCommentMapper.insert(entity);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<SuperFormComment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormComment::getId, id)
               .eq(SuperFormComment::getDelFlag, NOT_DELETED)
               .set(SuperFormComment::getDelFlag, DELETED);
        return superFormCommentMapper.update(null, wrapper);
    }
}
