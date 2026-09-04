package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireQuestionEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionnaireQuestionRepository;
import org.flowengine.admin.infrastructure.community.mapper.QuestionnaireQuestionMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 问卷题目仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class QuestionnaireQuestionRepositoryAdapter implements QuestionnaireQuestionRepository {

    private final QuestionnaireQuestionMapper questionnaireQuestionMapper;

    @Override
    public Optional<QuestionnaireQuestionEntity> findById(Long id) {
        QuestionnaireQuestionEntity entity = questionnaireQuestionMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<QuestionnaireQuestionEntity> findByQuestionnaireId(Long questionnaireId) {
        LambdaQueryWrapper<QuestionnaireQuestionEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireQuestionEntity::getQuestionnaireId, questionnaireId);
        wrapper.orderByAsc(QuestionnaireQuestionEntity::getSort);
        return questionnaireQuestionMapper.selectList(wrapper);
    }

    @Override
    public Integer countByQuestionnaireId(Long questionnaireId) {
        return questionnaireQuestionMapper.selectCountByQuestionnaireId(questionnaireId);
    }

    @Override
    public Long save(QuestionnaireQuestionEntity entity) {
        questionnaireQuestionMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(QuestionnaireQuestionEntity entity) {
        return questionnaireQuestionMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return questionnaireQuestionMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByQuestionnaireId(Long questionnaireId) {
        LambdaQueryWrapper<QuestionnaireQuestionEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireQuestionEntity::getQuestionnaireId, questionnaireId);
        return questionnaireQuestionMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean saveBatch(List<QuestionnaireQuestionEntity> entities) {
        for (QuestionnaireQuestionEntity entity : entities) {
            questionnaireQuestionMapper.insert(entity);
        }
        return true;
    }
}
