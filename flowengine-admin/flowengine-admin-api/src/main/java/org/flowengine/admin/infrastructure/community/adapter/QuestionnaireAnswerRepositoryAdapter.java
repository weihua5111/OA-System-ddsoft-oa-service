package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireAnswerEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionnaireAnswerRepository;
import org.flowengine.admin.infrastructure.community.mapper.QuestionnaireAnswerMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 问卷回答仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class QuestionnaireAnswerRepositoryAdapter implements QuestionnaireAnswerRepository {

    private final QuestionnaireAnswerMapper questionnaireAnswerMapper;

    @Override
    public Optional<QuestionnaireAnswerEntity> findById(Long id) {
        QuestionnaireAnswerEntity entity = questionnaireAnswerMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<QuestionnaireAnswerEntity> findByQuestionnaireId(Long questionnaireId) {
        LambdaQueryWrapper<QuestionnaireAnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, questionnaireId);
        wrapper.orderByDesc(QuestionnaireAnswerEntity::getSubmitTime);
        return questionnaireAnswerMapper.selectList(wrapper);
    }

    @Override
    public List<QuestionnaireAnswerEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<QuestionnaireAnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireAnswerEntity::getUserId, userId);
        wrapper.orderByDesc(QuestionnaireAnswerEntity::getSubmitTime);
        return questionnaireAnswerMapper.selectList(wrapper);
    }

    @Override
    public Optional<QuestionnaireAnswerEntity> findByQuestionnaireIdAndUserId(Long questionnaireId, Long userId) {
        LambdaQueryWrapper<QuestionnaireAnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, questionnaireId);
        wrapper.eq(QuestionnaireAnswerEntity::getUserId, userId);
        QuestionnaireAnswerEntity entity = questionnaireAnswerMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public Long countByQuestionnaireId(Long questionnaireId) {
        LambdaQueryWrapper<QuestionnaireAnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, questionnaireId);
        return questionnaireAnswerMapper.selectCount(wrapper);
    }

    @Override
    public boolean existsByQuestionnaireIdAndUserId(Long questionnaireId, Long userId) {
        LambdaQueryWrapper<QuestionnaireAnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, questionnaireId);
        wrapper.eq(QuestionnaireAnswerEntity::getUserId, userId);
        return questionnaireAnswerMapper.selectCount(wrapper) > 0;
    }

    @Override
    public Long save(QuestionnaireAnswerEntity entity) {
        questionnaireAnswerMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(QuestionnaireAnswerEntity entity) {
        return questionnaireAnswerMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return questionnaireAnswerMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByQuestionnaireId(Long questionnaireId) {
        LambdaQueryWrapper<QuestionnaireAnswerEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, questionnaireId);
        return questionnaireAnswerMapper.delete(wrapper) > 0;
    }

    @Override
    public IPage<AnswerVO> findAnswerPage(Integer pageNo, Integer pageSize, Long questionnaireId) {
        Page<AnswerVO> page = new Page<>(pageNo, pageSize);
        return questionnaireAnswerMapper.selectAnswerPage(page, questionnaireId);
    }

    @Override
    public IPage<AnswerVO> findMyAnswerPage(Integer pageNo, Integer pageSize, Long userId) {
        Page<AnswerVO> page = new Page<>(pageNo, pageSize);
        return questionnaireAnswerMapper.selectMyAnswerPage(page, userId);
    }
}
