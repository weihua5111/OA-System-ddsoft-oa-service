package org.flowengine.questionnaire.infrastructure.persistence.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.QuestionnaireResponse;
import org.flowengine.questionnaire.domain.repository.QuestionnaireResponseRepository;
import org.flowengine.questionnaire.infrastructure.persistence.converter.QuestionnaireConverter;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionnaireResponseMapper;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionnaireResponsePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 问卷响应仓储实现
 */
@Repository
@RequiredArgsConstructor
public class QuestionnaireResponseRepositoryImpl implements QuestionnaireResponseRepository {

    private final QuestionnaireResponseMapper responseMapper;

    @Override
    public Optional<QuestionnaireResponse> findById(String id) {
        QuestionnaireResponsePO po = responseMapper.selectById(Long.parseLong(id));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(QuestionnaireConverter.toDomain(po));
    }

    @Override
    public QuestionnaireResponse save(QuestionnaireResponse aggregate) {
        QuestionnaireResponsePO po = QuestionnaireConverter.toPO(aggregate);
        if (aggregate.isNew()) {
            responseMapper.insert(po);
        } else {
            responseMapper.updateById(po);
        }
        return aggregate;
    }

    @Override
    public void deleteById(String id) {
        responseMapper.deleteById(Long.parseLong(id));
    }

    @Override
    public boolean existsById(String id) {
        return responseMapper.selectById(Long.parseLong(id)) != null;
    }

    @Override
    public List<QuestionnaireResponse> findAll() {
        List<QuestionnaireResponsePO> pos = responseMapper.selectList(
                new LambdaQueryWrapper<QuestionnaireResponsePO>()
                        .eq(QuestionnaireResponsePO::getDelFlag, 0)
                        .orderByDesc(QuestionnaireResponsePO::getCreateTime)
        );
        return pos.stream().map(QuestionnaireConverter::toDomain).toList();
    }

    @Override
    public long count() {
        return responseMapper.selectCount(
                new LambdaQueryWrapper<QuestionnaireResponsePO>()
                        .eq(QuestionnaireResponsePO::getDelFlag, 0)
        );
    }

    @Override
    public List<QuestionnaireResponse> findByQuestionnaireId(String questionnaireId) {
        List<QuestionnaireResponsePO> pos = responseMapper.selectList(
                new LambdaQueryWrapper<QuestionnaireResponsePO>()
                        .eq(QuestionnaireResponsePO::getQuestionnaireId, Long.parseLong(questionnaireId))
                        .eq(QuestionnaireResponsePO::getDelFlag, 0)
                        .orderByDesc(QuestionnaireResponsePO::getSubmitTime)
        );
        return pos.stream().map(QuestionnaireConverter::toDomain).toList();
    }

    @Override
    public List<QuestionnaireResponse> findByUserId(String userId) {
        List<QuestionnaireResponsePO> pos = responseMapper.selectList(
                new LambdaQueryWrapper<QuestionnaireResponsePO>()
                        .eq(QuestionnaireResponsePO::getUserId, Long.parseLong(userId))
                        .eq(QuestionnaireResponsePO::getDelFlag, 0)
                        .orderByDesc(QuestionnaireResponsePO::getSubmitTime)
        );
        return pos.stream().map(QuestionnaireConverter::toDomain).toList();
    }

    @Override
    public Long countByQuestionnaireId(String questionnaireId) {
        return responseMapper.selectCount(
                new LambdaQueryWrapper<QuestionnaireResponsePO>()
                        .eq(QuestionnaireResponsePO::getQuestionnaireId, Long.parseLong(questionnaireId))
                        .eq(QuestionnaireResponsePO::getDelFlag, 0)
        );
    }

    @Override
    public boolean existsByQuestionnaireIdAndUserId(String questionnaireId, String userId) {
        return responseMapper.selectCount(
                new LambdaQueryWrapper<QuestionnaireResponsePO>()
                        .eq(QuestionnaireResponsePO::getQuestionnaireId, Long.parseLong(questionnaireId))
                        .eq(QuestionnaireResponsePO::getUserId, Long.parseLong(userId))
                        .eq(QuestionnaireResponsePO::getDelFlag, 0)
        ) > 0;
    }
}