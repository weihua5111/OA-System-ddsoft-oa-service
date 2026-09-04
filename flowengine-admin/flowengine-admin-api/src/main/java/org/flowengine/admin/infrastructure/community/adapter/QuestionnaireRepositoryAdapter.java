package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.community.dto.QuestionnaireQueryDTO;
import org.flowengine.admin.application.community.vo.QuestionnaireVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionnaireRepository;
import org.flowengine.admin.infrastructure.community.mapper.QuestionnaireMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 问卷仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class QuestionnaireRepositoryAdapter implements QuestionnaireRepository {

    private final QuestionnaireMapper questionnaireMapper;

    @Override
    public Optional<QuestionnaireEntity> findById(Long id) {
        QuestionnaireEntity entity = questionnaireMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public QuestionnaireEntity save(QuestionnaireEntity entity) {
        questionnaireMapper.insert(entity);
        return entity;
    }

    @Override
    public boolean updateById(QuestionnaireEntity entity) {
        return questionnaireMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return questionnaireMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<QuestionnaireVO> findQuestionnairePage(Integer pageNo, Integer pageSize, QuestionnaireQueryDTO dto) {
        Page<QuestionnaireVO> page = new Page<>(pageNo, pageSize);
        return questionnaireMapper.selectQuestionnairePage(page, dto);
    }

    @Override
    public IPage<QuestionnaireVO> findMyQuestionnairePage(Integer pageNo, Integer pageSize, Long userId, QuestionnaireQueryDTO dto) {
        Page<QuestionnaireVO> page = new Page<>(pageNo, pageSize);
        return questionnaireMapper.selectMyQuestionnairePage(page, userId, dto);
    }
}
