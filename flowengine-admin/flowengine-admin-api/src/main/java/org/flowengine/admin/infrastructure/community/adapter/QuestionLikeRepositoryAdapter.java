package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.QuestionLikeEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionLikeRepository;
import org.flowengine.admin.infrastructure.community.mapper.QuestionLikeMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 问答点赞仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class QuestionLikeRepositoryAdapter implements QuestionLikeRepository {

    private final QuestionLikeMapper questionLikeMapper;

    @Override
    public Optional<QuestionLikeEntity> findById(Long id) {
        QuestionLikeEntity entity = questionLikeMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<QuestionLikeEntity> findByQuestionIdAndUserId(Long questionId, Long userId) {
        LambdaQueryWrapper<QuestionLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionLikeEntity::getQuestionId, questionId);
        wrapper.eq(QuestionLikeEntity::getUserId, userId);
        QuestionLikeEntity entity = questionLikeMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<QuestionLikeEntity> findByQuestionId(Long questionId) {
        LambdaQueryWrapper<QuestionLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionLikeEntity::getQuestionId, questionId);
        wrapper.orderByDesc(QuestionLikeEntity::getCreateTime);
        return questionLikeMapper.selectList(wrapper);
    }

    @Override
    public Long countByQuestionId(Long questionId) {
        LambdaQueryWrapper<QuestionLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionLikeEntity::getQuestionId, questionId);
        return questionLikeMapper.selectCount(wrapper);
    }

    @Override
    public Long save(QuestionLikeEntity entity) {
        questionLikeMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(QuestionLikeEntity entity) {
        return questionLikeMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return questionLikeMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByQuestionIdAndUserId(Long questionId, Long userId) {
        LambdaQueryWrapper<QuestionLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionLikeEntity::getQuestionId, questionId);
        wrapper.eq(QuestionLikeEntity::getUserId, userId);
        return questionLikeMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean existsByQuestionIdAndUserId(Long questionId, Long userId) {
        LambdaQueryWrapper<QuestionLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionLikeEntity::getQuestionId, questionId);
        wrapper.eq(QuestionLikeEntity::getUserId, userId);
        return questionLikeMapper.selectCount(wrapper) > 0;
    }
}
