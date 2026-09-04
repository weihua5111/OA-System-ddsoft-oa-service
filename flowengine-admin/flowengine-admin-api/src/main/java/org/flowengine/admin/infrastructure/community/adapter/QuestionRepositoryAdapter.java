package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.dto.QuestionQueryDTO;
import org.flowengine.admin.application.community.vo.QuestionVO;
import org.flowengine.admin.domain.model.community.entity.QuestionEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionRepository;
import org.flowengine.admin.infrastructure.community.mapper.QuestionMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 问题仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class QuestionRepositoryAdapter implements QuestionRepository {

    private final QuestionMapper questionMapper;

    @Override
    public Optional<QuestionEntity> findById(Long id) {
        QuestionEntity entity = questionMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public QuestionEntity save(QuestionEntity entity) {
        questionMapper.insert(entity);
        return entity;
    }

    @Override
    public boolean updateById(QuestionEntity entity) {
        return questionMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return questionMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<QuestionVO> findQuestionPage(Integer pageNo, Integer pageSize, QuestionQueryDTO dto) {
        Page<QuestionVO> page = new Page<>(pageNo, pageSize);
        return questionMapper.selectQuestionPage(page, dto);
    }

    @Override
    public IPage<QuestionVO> findMyQuestionPage(Integer pageNo, Integer pageSize, Long userId, QuestionQueryDTO dto) {
        Page<QuestionVO> page = new Page<>(pageNo, pageSize);
        return questionMapper.selectMyQuestionPage(page, userId, dto);
    }
}
