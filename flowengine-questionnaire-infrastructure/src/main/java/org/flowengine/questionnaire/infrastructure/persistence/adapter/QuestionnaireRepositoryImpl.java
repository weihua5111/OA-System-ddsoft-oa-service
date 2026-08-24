package org.flowengine.questionnaire.infrastructure.persistence.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.Questionnaire;
import org.flowengine.questionnaire.domain.repository.QuestionnaireRepository;
import org.flowengine.questionnaire.infrastructure.persistence.converter.QuestionnaireConverter;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionnaireMapper;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionMapper;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionOptionMapper;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionPO;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionnairePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 问卷仓储实现
 */
@Repository
@RequiredArgsConstructor
public class QuestionnaireRepositoryImpl implements QuestionnaireRepository {

    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;

    @Override
    public Optional<Questionnaire> findById(String id) {
        QuestionnairePO po = questionnaireMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }
        Questionnaire domain = QuestionnaireConverter.toDomain(po);
        loadQuestions(domain);
        return Optional.of(domain);
    }

    @Override
    public Questionnaire save(Questionnaire aggregate) {
        QuestionnairePO po = QuestionnaireConverter.toPO(aggregate);
        if (aggregate.isNew()) {
            questionnaireMapper.insert(po);
        } else {
            questionnaireMapper.updateById(po);
        }
        return aggregate;
    }

    @Override
    public void deleteById(String id) {
        questionnaireMapper.deleteById(id);
    }

    @Override
    public boolean existsById(String id) {
        return questionnaireMapper.selectById(id) != null;
    }

    @Override
    public List<Questionnaire> findAll() {
        List<QuestionnairePO> pos = questionnaireMapper.selectList(
                new LambdaQueryWrapper<QuestionnairePO>()
                        .eq(QuestionnairePO::getDelFlag, 0)
                        .orderByDesc(QuestionnairePO::getCreateTime)
        );
        return pos.stream().map(QuestionnaireConverter::toDomain).toList();
    }

    @Override
    public long count() {
        return questionnaireMapper.selectCount(
                new LambdaQueryWrapper<QuestionnairePO>()
                        .eq(QuestionnairePO::getDelFlag, 0)
        );
    }

    private void loadQuestions(Questionnaire questionnaire) {
        if (questionnaire.getId() == null) {
            return;
        }
        List<QuestionPO> questions = questionMapper.selectList(
                new LambdaQueryWrapper<QuestionPO>()
                        .eq(QuestionPO::getQuestionnaireId, questionnaire.getId().toString())
                        .eq(QuestionPO::getDelFlag, 0)
                        .orderByAsc(QuestionPO::getSortOrder)
        );
        questions.forEach(q -> {
            org.flowengine.questionnaire.domain.model.questionnaire.aggregate.Question question =
                    QuestionnaireConverter.toDomain(q);
            questionnaire.getQuestions().add(question);
        });
    }

    @Override
    public List<Questionnaire> findByCategoryId(String categoryId) {
        List<QuestionnairePO> pos = questionnaireMapper.selectList(
                new LambdaQueryWrapper<QuestionnairePO>()
                        .eq(QuestionnairePO::getCategoryId, categoryId)
                        .eq(QuestionnairePO::getDelFlag, 0)
                        .orderByDesc(QuestionnairePO::getCreateTime)
        );
        return pos.stream().map(QuestionnaireConverter::toDomain).toList();
    }

    @Override
    public List<Questionnaire> findByStatus(Integer status) {
        List<QuestionnairePO> pos = questionnaireMapper.selectList(
                new LambdaQueryWrapper<QuestionnairePO>()
                        .eq(QuestionnairePO::getStatus, status)
                        .eq(QuestionnairePO::getDelFlag, 0)
                        .orderByDesc(QuestionnairePO::getCreateTime)
        );
        return pos.stream().map(QuestionnaireConverter::toDomain).toList();
    }

    @Override
    public Long countByCategoryId(String categoryId) {
        return questionnaireMapper.selectCount(
                new LambdaQueryWrapper<QuestionnairePO>()
                        .eq(QuestionnairePO::getCategoryId, categoryId)
                        .eq(QuestionnairePO::getDelFlag, 0)
        );
    }
}