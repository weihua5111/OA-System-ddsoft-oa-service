package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.QuestionCollectEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionCollectRepository;
import org.flowengine.admin.infrastructure.community.mapper.QuestionCollectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 问答收藏仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class QuestionCollectRepositoryAdapter implements QuestionCollectRepository {

    private final QuestionCollectMapper questionCollectMapper;

    @Override
    public Optional<QuestionCollectEntity> findById(Long id) {
        QuestionCollectEntity entity = questionCollectMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<QuestionCollectEntity> findByQuestionIdAndUserId(Long questionId, Long userId) {
        LambdaQueryWrapper<QuestionCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionCollectEntity::getQuestionId, questionId);
        wrapper.eq(QuestionCollectEntity::getUserId, userId);
        QuestionCollectEntity entity = questionCollectMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<QuestionCollectEntity> findByQuestionId(Long questionId) {
        LambdaQueryWrapper<QuestionCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionCollectEntity::getQuestionId, questionId);
        wrapper.orderByDesc(QuestionCollectEntity::getCreateTime);
        return questionCollectMapper.selectList(wrapper);
    }

    @Override
    public List<QuestionCollectEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<QuestionCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionCollectEntity::getUserId, userId);
        wrapper.orderByDesc(QuestionCollectEntity::getCreateTime);
        return questionCollectMapper.selectList(wrapper);
    }

    @Override
    public Long countByQuestionId(Long questionId) {
        LambdaQueryWrapper<QuestionCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionCollectEntity::getQuestionId, questionId);
        return questionCollectMapper.selectCount(wrapper);
    }

    @Override
    public Long save(QuestionCollectEntity entity) {
        questionCollectMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(QuestionCollectEntity entity) {
        return questionCollectMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return questionCollectMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByQuestionIdAndUserId(Long questionId, Long userId) {
        LambdaQueryWrapper<QuestionCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionCollectEntity::getQuestionId, questionId);
        wrapper.eq(QuestionCollectEntity::getUserId, userId);
        return questionCollectMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean existsByQuestionIdAndUserId(Long questionId, Long userId) {
        LambdaQueryWrapper<QuestionCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionCollectEntity::getQuestionId, questionId);
        wrapper.eq(QuestionCollectEntity::getUserId, userId);
        return questionCollectMapper.selectCount(wrapper) > 0;
    }
}
