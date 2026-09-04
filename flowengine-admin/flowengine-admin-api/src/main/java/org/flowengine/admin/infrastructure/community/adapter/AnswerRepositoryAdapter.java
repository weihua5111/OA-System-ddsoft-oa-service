package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.AnswerEntity;
import org.flowengine.admin.domain.model.community.repository.AnswerRepository;
import org.flowengine.admin.infrastructure.community.mapper.AnswerMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 问答回答仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class AnswerRepositoryAdapter implements AnswerRepository {

    private final AnswerMapper answerMapper;

    @Override
    public Optional<AnswerEntity> findById(Long id) {
        AnswerEntity entity = answerMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<AnswerEntity> findByQuestionId(Long questionId) {
        LambdaQueryWrapper<AnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerEntity::getQuestionId, questionId);
        wrapper.orderByDesc(AnswerEntity::getIsAccepted);
        wrapper.orderByDesc(AnswerEntity::getCreateTime);
        return answerMapper.selectList(wrapper);
    }

    @Override
    public List<AnswerEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<AnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerEntity::getUserId, userId);
        wrapper.orderByDesc(AnswerEntity::getCreateTime);
        return answerMapper.selectList(wrapper);
    }

    @Override
    public Optional<AnswerEntity> findAcceptedByQuestionId(Long questionId) {
        LambdaQueryWrapper<AnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerEntity::getQuestionId, questionId);
        wrapper.eq(AnswerEntity::getIsAccepted, AnswerEntity.IS_ACCEPTED_YES);
        AnswerEntity entity = answerMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public Long countByQuestionId(Long questionId) {
        LambdaQueryWrapper<AnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerEntity::getQuestionId, questionId);
        return answerMapper.selectCount(wrapper);
    }

    @Override
    public Long save(AnswerEntity entity) {
        answerMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(AnswerEntity entity) {
        return answerMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return answerMapper.deleteById(id) > 0;
    }

    @Override
    public boolean acceptAnswer(Long answerId) {
        AnswerEntity entity = answerMapper.selectById(answerId);
        if (entity == null) {
            return false;
        }
        
        // 先取消该问题的其他回答的采纳状态
        LambdaQueryWrapper<AnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerEntity::getQuestionId, entity.getQuestionId());
        wrapper.eq(AnswerEntity::getIsAccepted, AnswerEntity.IS_ACCEPTED_YES);
        AnswerEntity cancelEntity = new AnswerEntity();
        cancelEntity.setIsAccepted(AnswerEntity.IS_ACCEPTED_NO);
        answerMapper.update(cancelEntity, wrapper);
        
        // 设置当前回答为采纳状态
        entity.setIsAccepted(AnswerEntity.IS_ACCEPTED_YES);
        return answerMapper.updateById(entity) > 0;
    }

    @Override
    public boolean cancelAccept(Long questionId) {
        LambdaQueryWrapper<AnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AnswerEntity::getQuestionId, questionId);
        wrapper.eq(AnswerEntity::getIsAccepted, AnswerEntity.IS_ACCEPTED_YES);
        
        AnswerEntity entity = new AnswerEntity();
        entity.setIsAccepted(AnswerEntity.IS_ACCEPTED_NO);
        return answerMapper.update(entity, wrapper) > 0;
    }

    @Override
    public boolean incrementLikeCount(Long answerId) {
        AnswerEntity entity = answerMapper.selectById(answerId);
        if (entity == null) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() == null ? 1 : entity.getLikeCount() + 1);
        return answerMapper.updateById(entity) > 0;
    }

    @Override
    public boolean decrementLikeCount(Long answerId) {
        AnswerEntity entity = answerMapper.selectById(answerId);
        if (entity == null || entity.getLikeCount() == null || entity.getLikeCount() <= 0) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() - 1);
        return answerMapper.updateById(entity) > 0;
    }

    @Override
    public IPage<AnswerVO> findAnswerPage(Integer pageNo, Integer pageSize, Long questionId) {
        Page<AnswerVO> page = new Page<>(pageNo, pageSize);
        return answerMapper.selectAnswerPage(page, questionId);
    }
}
